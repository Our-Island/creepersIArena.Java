package top.ourisland.creepersiarena.game.runtime

import top.ourisland.creepersiarena.game.api.*
import java.util.*
import java.util.concurrent.CompletionStage
import java.util.concurrent.atomic.AtomicReference
import java.util.function.Consumer
import kotlinx.coroutines.*
import kotlinx.coroutines.channels.Channel

internal class GameSessionRuntime<S : GameState>(
    private val parent: CoroutineScope,
    val context: Creation,
    private val logic: GameSessionLogic<S>,
    private val dispatcher: GameEffectDispatcher,
    private val hooks: SessionHooks,
) : GameSession {

    private var state = logic.initialState()
    private val published = AtomicReference(snapshotOf(state, 0))
    private val mailbox = SessionMailbox { snapshot().revision() }
    private val seen = HashSet<CommandId>()
    private val observers = mutableSetOf<Channel<GameSnapshot>>()
    private val participants = mutableMapOf<Participation, CoroutineScope>()
    private val cleanup = CompletableDeferred<Unit>()
    private val ready = CompletableDeferred<Unit>()
    private val stopReason = AtomicReference<String?>()
    private val effects = Channel<Batch>(Channel.UNLIMITED)
    private lateinit var actor: Job
    private lateinit var sessionScope: CoroutineScope
    private lateinit var phaseScope: CoroutineScope
    private var sequence = 0L

    private val status = AtomicReference(Lifecycle.CREATED)
    val lifecycle: Lifecycle get() = status.get()

    private class Batch(
        val owner: CoroutineScope,
        val sequence: Long,
        val snapshot: GameSnapshot,
        val participation: Participation?,
        val effects: List<GameEffect>,
    )

    suspend fun start() {
        check(status.compareAndSet(Lifecycle.CREATED, Lifecycle.STARTING))
        actor = parent.launch(
            CoroutineName("session-${context.session.value}"),
            CoroutineStart.UNDISPATCHED
        ) {
            var failure: Throwable? = null
            try {
                coroutineScope {
                    sessionScope = this
                    phaseScope = newPhase(snapshot().phase())
                    hooks.starting(context, snapshot())
                    ensureActive()
                    launch {
                        for (batch in effects) dispatch(batch)
                    }

                    check(status.compareAndSet(Lifecycle.STARTING, Lifecycle.ACTIVE))
                    ready.complete(Unit)
                    while (isActive) process(mailbox.receive())
                }
            } catch (error: Throwable) {
                if (error !is CancellationException || isActive) {
                    failure = error
                    status.set(Lifecycle.FAILED)
                    logger.log(
                        System.Logger.Level.ERROR,
                        "Session $context failed at command $sequence",
                        error
                    )
                }
                ready.completeExceptionally(error)
            } finally {
                status.set(Lifecycle.ENDING)
                mailbox.close()
                effects.cancel()
                synchronized(observers) {
                    observers.forEach { it.cancel() }
                    observers.clear()
                }
                try {
                    withContext(NonCancellable) {
                        val reason =
                            stopReason.get() ?: if (failure == null) "cancelled" else "failed"
                        hooks.ending(context, snapshot(), reason, failure)
                    }
                    cleanup.complete(Unit)
                } catch (error: Throwable) {
                    logger.log(System.Logger.Level.ERROR, "Session cleanup failed: $context", error)
                    cleanup.completeExceptionally(error)
                } finally {
                    status.set(Lifecycle.ENDED)
                }
            }
        }
        ready.await()
    }

    private fun newPhase(id: PhaseInstanceId) = CoroutineScope(
        sessionScope.coroutineContext +
            SupervisorJob(sessionScope.coroutineContext.job) +
            CoroutineName("phase-${id.value}")
    )

    private fun snapshotOf(value: S, revision: Long) = logic.snapshot(value, revision).also {
        check(it.session() == context.session && it.revision() == revision) {
            "Invalid snapshot identity"
        }
    }

    override fun snapshot(): GameSnapshot = published.get()

    override fun submit(input: Envelope): CompletionStage<Receipt> {
        if (lifecycle == Lifecycle.ACTIVE)
            return mailbox.offer(input)

        mailbox.rejected()
        return java.util.concurrent.CompletableFuture.completedStage(
            Receipt(
                Outcome.CLOSED,
                snapshot().revision()
            )
        )
    }

    fun metrics() = mailbox.metrics()

    override fun observe(listener: Consumer<GameSnapshot>): AutoCloseable {
        val updates = Channel<GameSnapshot>(Channel.UNLIMITED)
        synchronized(observers) {
            check(lifecycle == Lifecycle.ACTIVE)
            observers.add(updates)
            updates.trySend(snapshot())
        }

        val subscription = sessionScope.launch {
            try {
                for (value in updates) listener.accept(value)
            } catch (error: Exception) {
                if (error !is CancellationException) {
                    logger.log(System.Logger.Level.WARNING, "Snapshot listener failed", error)
                }
            } finally {
                synchronized(observers) { observers.remove(updates) }
                updates.cancel()
            }
        }

        return AutoCloseable {
            synchronized(observers) { observers.remove(updates) }
            subscription.cancel()
            updates.cancel()
        }
    }

    private suspend fun process(item: Pending) {
        try {
            val outcome = decide(item.input, ++sequence)
            if (outcome != Outcome.ACCEPTED) mailbox.rejected()
            item.result.complete(Receipt(outcome, snapshot().revision()))
        } catch (error: Throwable) {
            item.result.completeExceptionally(error)
            throw error
        }
    }

    private fun validParticipant(view: GameSnapshot, token: Participation?): Boolean =
        token == null || (view as? ParticipantSnapshot)?.players()
                ?.get(token.player)?.participation == token

    private suspend fun decide(input: Envelope, order: Long): Outcome {
        val before = snapshot()

        if (
            input.session != context.session ||
            input.observedRevision !in 0..before.revision() ||
            input.phase != null && input.phase != before.phase() ||
            !validParticipant(before, input.participation)
        ) {
            return Outcome.STALE
        }

        if (!seen.add(input.id)) return Outcome.DUPLICATE

        val transition = logic.reduce(state, input)
        if (transition.accepted) {
            val next = snapshotOf(transition.state, before.revision() + 1)
            if (before.phase() != next.phase()) {
                phaseScope.coroutineContext.job.cancelAndJoin()
                participants.clear()
                phaseScope = newPhase(next.phase())
            } else {
                val iterator = participants.iterator()
                while (iterator.hasNext()) {
                    val (token, owner) = iterator.next()
                    if (!validParticipant(next, token)) {
                        owner.coroutineContext.job.cancelAndJoin()
                        iterator.remove()
                    }
                }
            }
            currentCoroutineContext().ensureActive()

            state = transition.state
            synchronized(observers) {
                published.set(next)
                observers.forEach { it.trySend(next) }
            }
        } else {
            check(transition.state == state) { "Rejected command changed state" }
        }

        if (transition.effects.isNotEmpty()) {
            val token = input.participation
            val owner = if (token == null || !validParticipant(snapshot(), token)) {
                phaseScope
            } else {
                participants.getOrPut(token) {
                    CoroutineScope(
                        phaseScope.coroutineContext + SupervisorJob(phaseScope.coroutineContext.job)
                    )
                }
            }

            effects.send(Batch(owner, order, snapshot(), token, transition.effects))
        }

        return if (transition.accepted) Outcome.ACCEPTED else Outcome.REJECTED
    }

    private suspend fun dispatch(batch: Batch) {
        for ((index, effect) in batch.effects.withIndex()) {
            if (!batch.owner.isActive || !validParticipant(snapshot(), batch.participation)) return

            val id = EffectId(context.session, batch.sequence, index)
            val completion = try {
                batch.owner.async { dispatcher.dispatch(id, effect) }.await()
            } catch (cancelled: CancellationException) {
                currentCoroutineContext().ensureActive()
                if (!batch.owner.isActive) return
                throw IllegalStateException("Effect $id cancelled unexpectedly", cancelled)
            }

            if (completion != null) {
                submit(
                    Envelope(
                        CommandId(UUID.randomUUID()),
                        context.session,
                        batch.snapshot.revision(),
                        batch.snapshot.phase(),
                        batch.participation,
                        completion
                    )
                )
            }
        }
    }

    fun onCompletion(block: () -> Unit) {
        actor.invokeOnCompletion { block() }
    }

    suspend fun close(reason: String) {
        if (stopReason.compareAndSet(null, reason)) {
            status.compareAndSet(Lifecycle.ACTIVE, Lifecycle.ENDING)
            actor.cancel(CancellationException(reason))
        }

        actor.join()
        cleanup.await()
    }

    private companion object {

        val logger = System.getLogger(GameSessionRuntime::class.java.name)

    }

}
