package top.ourisland.creepersiarena.game.runtime

import org.slf4j.Logger
import top.ourisland.creepersiarena.game.api.*
import top.ourisland.creepersiarena.game.api.player.Connection
import top.ourisland.creepersiarena.game.runtime.player.*
import java.util.*
import java.util.concurrent.CompletionStage
import java.util.concurrent.atomic.AtomicReference
import java.util.function.Consumer
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.*
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.future.asCompletableFuture

internal class GameSessionRuntime<S : GameState>(
    private val parent: CoroutineScope,
    override val context: Creation,
    private val logic: GameSessionLogic<S>,
    private val dispatcher: GameEffectDispatcher,
    private val logger: Logger,
    private val hooks: SessionHooks,
    private val rotate: (suspend (Creation) -> Unit)?,
) : RunningSession {

    private var state = logic.initialState()
    private val published = AtomicReference(snapshotOf(state, 0))
    private val mailbox = SessionMailbox { snapshot().revision() }
    private val seen = ReplayWindow()
    private val observers = mutableSetOf<Channel<GameSnapshot>>()
    private val participants = mutableMapOf<Participation, CoroutineScope>()
    private val cleanup = CompletableDeferred<Unit>()
    private val ready = CompletableDeferred<Unit>()
    private val stopReason = AtomicReference<String?>()
    private val effects = EffectQueue()
    private val timers = mutableMapOf<Connection, Pair<PlayerEffect, Job>>()
    private lateinit var actor: Job
    private lateinit var sessionScope: CoroutineScope
    private lateinit var phaseScope: CoroutineScope
    private var sequence = 0L
    private var rotating = false

    private val status = AtomicReference(Lifecycle.CREATED)
    val lifecycle: Lifecycle get() = status.get()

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
                    check(status.compareAndSet(Lifecycle.STARTING, Lifecycle.ACTIVE))
                    ready.complete(Unit)
                    while (isActive) process(mailbox.receive())
                }
            } catch (error: Throwable) {
                if (error !is CancellationException || isActive) {
                    failure = error
                    status.set(Lifecycle.FAILED)
                    logger.error("Session {} failed at command {}", context, sequence, error)
                }
                ready.completeExceptionally(error)
            } finally {
                status.set(Lifecycle.ENDING)
                mailbox.close()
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
                    logger.error("Session cleanup failed: {}", context, error)
                    cleanup.completeExceptionally(error)
                } finally {
                    status.set(Lifecycle.ENDED)
                }
            }
        }
        ready.await()
    }

    private fun newPhase(id: PhaseInstanceId) =
        CoroutineScope(
            sessionScope.coroutineContext +
                    SupervisorJob(sessionScope.coroutineContext.job) +
                    CoroutineName("phase-${id.value}")
        )

    private fun snapshotOf(value: S, revision: Long) =
        logic.snapshot(value, revision).also {
            check(it.session() == context.session && it.revision() == revision) {
                "Invalid snapshot identity"
            }
        }

    override fun snapshot(): GameSnapshot =
        published.get()

    override fun submit(input: Envelope): CompletionStage<Receipt> =
        enqueue(input).asCompletableFuture()

    override suspend fun send(input: Envelope): Receipt =
        enqueue(input).await()

    suspend fun deliverLifecycle(command: GameCommand): Receipt {
        val input = prepare(command).copy(phase = null)
        while (true) {
            val item = mailbox.deliver(input, Pending.Origin.LIFECYCLE)
            val receipt = item.result.await()
            if (receipt.outcome != Outcome.BUSY) return receipt
            withTimeoutOrNull(10.seconds) { effects.awaitRoom(item.requiredEffects) }
                ?: return receipt
        }
    }

    private fun enqueue(input: Envelope): Deferred<Receipt> {
        if (lifecycle == Lifecycle.ACTIVE)
            return mailbox.offer(input)

        mailbox.rejected()
        return CompletableDeferred(
            Receipt(
                Outcome.CLOSED,
                snapshot().revision()
            )
        )
    }

    fun metrics() =
        mailbox.metrics()

    override fun observe(listener: Consumer<GameSnapshot>): AutoCloseable {
        val updates = Channel<GameSnapshot>(32, BufferOverflow.DROP_OLDEST)
        val initial = synchronized(observers) {
            check(lifecycle == Lifecycle.ACTIVE)
            observers.add(updates)
            snapshot()
        }

        val subscription = sessionScope.launch {
            try {
                listener.accept(initial)
                for (value in updates) listener.accept(value)
            } catch (error: Exception) {
                if (error !is CancellationException) {
                    logger.warn("Snapshot listener failed for session {}", context.session, error)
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
            val outcome = decide(item, ++sequence)
            check(item.origin != Pending.Origin.COMPLETION || outcome != Outcome.BUSY) {
                "Effect completion overloaded at command $sequence"
            }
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

    private suspend fun decide(item: Pending, order: Long): Outcome {
        val input = item.input
        val before = snapshot()
        if (rotating) {
            when (input.command) {
                is Login, is Disconnect, is ReloadPlayers -> Unit
                else -> return Outcome.STALE
            }
        }

        if (
            input.session != context.session ||
            input.observedRevision !in 0..before.revision() ||
            input.phase != null && input.phase != before.phase() ||
            !validParticipant(before, input.participation)
        ) {
            return Outcome.STALE
        }

        val external = item.origin == Pending.Origin.PUBLIC
        if (external) seen.check(input)?.let { return it }

        val transition = logic.reduce(state, input)
        val count = transition.effects.size
        if (!effects.hasRoom(count)) {
            if (item.origin == Pending.Origin.LIFECYCLE && count > EffectQueue.CAPACITY)
                return Outcome.REJECTED
            item.requiredEffects = count
            return Outcome.BUSY
        }
        require(
            input.participation != null || transition.effects.none { it is IndependentPlayerEffect }
        ) {
            "Independent player effects require a participation"
        }

        val revision = before.revision() + if (transition.accepted) 1 else 0
        if (external && !seen.remember(input, revision)) return Outcome.BUSY

        if (transition.accepted) {
            val next = snapshotOf(transition.state, revision)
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

            timers.entries.removeIf { (_, scheduled) ->
                val (effect, job) = scheduled
                if (before.phase() != next.phase() || !effect.appliesTo(next))
                    job.cancel()
                !job.isActive
            }
            state = transition.state
            synchronized(observers) {
                published.set(next)
                observers.forEach { it.trySend(next) }
            }
        } else {
            check(transition.state == state) { "Rejected command changed state" }
        }

        val view = snapshot()
        transition.effects.forEachIndexed { index, effect ->
            val id = EffectId(context.session, order, index)
            val participant = when (effect) {
                is RecipientEffect -> effect.recipient
                is PlayerEffect, RotateArena -> null
                else -> input.participation
            }
            schedule(id, effect, view, participant)
        }

        return if (transition.accepted) Outcome.ACCEPTED else Outcome.REJECTED
    }

    private fun schedule(
        id: EffectId,
        effect: GameEffect,
        view: GameSnapshot,
        token: Participation?,
    ) {
        if (effect === RotateArena) {
            val replace = checkNotNull(rotate) { "Rotation requires a game coordinator" }
            rotating = true
            effects.schedule(sessionScope, null) {
                parent.launch {
                    try {
                        replace(context)
                    } catch (error: Exception) {
                        ensureActive()
                        logger.error("Arena rotation failed for {}", context, error)
                        close("rotation failed")
                    }
                }
            }
            return
        }
        if (effect is PlayerEffect && effect.scheduled) {
            timers.remove(effect.connection)?.second?.cancel()
            val job = sessionScope.launch {
                val command = dispatcher.dispatch(id, effect)
                    ?: return@launch
                ensureActive()
                mailbox.deliver(
                    Envelope(
                        CommandId(UUID.randomUUID()), context.session, view.revision(),
                        view.phase(), null, command
                    )
                )
            }
            timers[effect.connection] = effect to job
            return
        }
        if (!validParticipant(view, token))
            return

        val owner = if (token == null) {
            phaseScope
        } else {
            participants.getOrPut(token) {
                val parent = phaseScope.coroutineContext
                CoroutineScope(parent + SupervisorJob(parent.job))
            }
        }
        val target = when (effect) {
            is RecipientEffect, is IndependentPlayerEffect ->
                token?.let { Connection(it.player, it.connection) }

            is PlayerEffect -> effect.connection
            else -> null
        }

        effects.schedule(sessionScope, target) dispatch@{
            if (!owner.isActive)
                return@dispatch

            if (effect is PlayerEffect && !effect.appliesTo(snapshot()))
                return@dispatch

            val completion = try {
                owner.async { dispatcher.dispatch(id, effect) }.await()
            } catch (cancelled: CancellationException) {
                currentCoroutineContext().ensureActive()
                if (!owner.isActive) return@dispatch

                throw IllegalStateException("Effect $id cancelled unexpectedly", cancelled)
            } ?: return@dispatch

            val input = Envelope(
                CommandId(UUID.randomUUID()),
                context.session,
                view.revision(),
                view.phase(),
                token,
                completion
            )
            mailbox.deliver(input)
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

}
