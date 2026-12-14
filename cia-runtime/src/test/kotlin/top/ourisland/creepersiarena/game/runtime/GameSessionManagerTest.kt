package top.ourisland.creepersiarena.game.runtime

import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.slf4j.helpers.NOPLogger.NOP_LOGGER
import top.ourisland.creepersiarena.game.api.*
import java.util.*
import kotlinx.coroutines.*
import kotlinx.coroutines.future.await
import kotlinx.coroutines.test.runTest

class GameSessionManagerTest {

    private val mode = GameModeId(
        ContentId(
            Namespace("test"),
            "counter"
        )
    )
    private val arenas = listOf(
        ArenaId("first"),
        ArenaId("second"),
        ArenaId("third")
    )
    private val token = Participation(
        PlayerId(UUID.randomUUID()),
        UUID.randomUUID(),
        UUID.randomUUID()
    )
    private val other = token.copy(player = PlayerId(UUID.randomUUID()))
    private val log = mutableListOf<String>()
    private val registry = GameDefinitionRegistry()
    private val clock = LogicalClock(NOP_LOGGER)
    private val started = CompletableDeferred<Unit>()
    private val cancelled = CompletableDeferred<Unit>()

    private enum class Input : GameCommand {

        INCREMENT,
        REJECT,
        NEXT,
        LEAVE,
        EMIT,
        BURST,
        SUSPEND,
        TRANSFER,
        DISPLAY,
        FAIL

    }

    private enum class Effect : GameEffect {

        FIRST,
        SECOND,
        WAIT

    }

    private enum class PlayerWork : IndependentPlayerEffect {

        TRANSFER,
        DISPLAY

    }

    private data class State(
        val count: Int,
        val phase: PhaseInstanceId,
        val joined: Boolean
    ) : GameState

    private inner class Mode : GameModeDefinition<State> {

        override fun id() =
            mode

        override fun createSession(context: Creation) =
            object : GameSessionLogic<State> {

                override fun initialState() =
                    State(0, PhaseInstanceId(UUID.randomUUID()), true)

                override fun reduce(state: State, input: Envelope): Transition<State> =
                    when (input.command) {
                        Input.INCREMENT -> Transition(
                            state.copy(count = state.count + 1),
                            emptyList(),
                            true
                        )

                        Input.NEXT -> Transition(
                            state.copy(phase = PhaseInstanceId(UUID.randomUUID())),
                            emptyList(),
                            true
                        )

                        Input.LEAVE ->
                            Transition(
                                state.copy(joined = false),
                                emptyList(),
                                true
                            )

                        Input.EMIT ->
                            Transition(
                                state,
                                listOf(Effect.FIRST, Effect.SECOND),
                                true
                            )

                        Input.BURST -> Transition(
                            state,
                            listOf(Effect.WAIT) + List(1023) { Effect.SECOND },
                            true,
                        )

                        Input.SUSPEND ->
                            Transition(
                                state,
                                listOf(Effect.WAIT),
                                true
                            )

                        Input.TRANSFER -> Transition(state, listOf(PlayerWork.TRANSFER), true)
                        Input.DISPLAY -> Transition(state, listOf(PlayerWork.DISPLAY), true)

                        Input.FAIL ->
                            error("broken reducer")

                        else -> Transition(
                            state,
                            emptyList(),
                            false
                        )
                    }

                override fun snapshot(state: State, revision: Long): GameSnapshot {
                    val players = if (state.joined) {
                        listOf(token, other).associateBy(
                            Participation::player,
                            { PlayerSnapshot(it, PlayerState.IN_GAME) }
                        )
                    } else {
                        emptyMap()
                    }

                    return SessionSnapshot(context.session, revision, state.phase, players)
                }
            }

    }

    private fun CoroutineScope.manager(
        failStart: Boolean = false,
        failEnd: Boolean = false
    ): GameSessionManager {
        registry.register(Mode())
        val dispatcher = GameEffectDispatcher { id, effect ->
            log += "${id.sequence}:${id.index}:$effect"
            when (effect) {
                Effect.FIRST -> Input.INCREMENT
                Effect.WAIT, PlayerWork.TRANSFER -> try {
                    started.complete(Unit)
                    clock.await(GameSeconds(1)).await()
                    Input.INCREMENT
                } finally {
                    cancelled.complete(Unit)
                }

                else -> null
            }
        }

        val hooks = object : SessionHooks {

            override suspend fun starting(context: Creation, initial: GameSnapshot) {
                log += "start:${context.arena.value}"
                if (failStart) error("startup failed")
            }

            override suspend fun ending(
                context: Creation,
                last: GameSnapshot,
                reason: String,
                failure: Throwable?
            ) {
                log += "end:${context.arena.value}:$reason"
                if (failEnd) error("cleanup failed")
            }

        }

        return GameSessionManager(
            this,
            registry,
            { arenas },
            dispatcher,
            NOP_LOGGER,
            hooks
        )
    }

    private fun GameSession.input(command: Input) =
        Envelope(
            CommandId(UUID.randomUUID()),
            snapshot().session(),
            snapshot().revision(),
            null,
            null,
            command
        )

    @Test
    fun cancellingEitherCallerLeavesQueuedCommandsInOrder() =
        runTest {
            val manager = manager()
            val session = manager.start(mode)
            val first = session.prepare(Input.INCREMENT)
            val waiting = launch(start = CoroutineStart.UNDISPATCHED) { session.send(first) }
            waiting.cancel()

            val second = session
                    .submit(session.prepare(Input.INCREMENT))
                    .toCompletableFuture()
            second.cancel(false)

            assertEquals(Receipt(Outcome.DUPLICATE, 2), session.send(first))
            assertEquals(Receipt(Outcome.ACCEPTED, 3), session.send(Input.INCREMENT))
            manager.close()
        }

    @Test
    fun delayedCommandRetainsOriginalPhaseAndParticipation() =
        runTest {
            val manager = manager()
            val session = manager.start(mode)
            val beforePhase = session.prepare(Input.INCREMENT, token)

            session.send(Input.NEXT)
            assertEquals(Outcome.STALE, session.send(beforePhase).outcome)

            val beforeLeave = session.prepare(Input.INCREMENT, token)
            session.send(Input.LEAVE)
            assertEquals(Outcome.STALE, session.send(beforeLeave).outcome)

            manager.close()
            assertEquals(Outcome.CLOSED, session.send(Input.INCREMENT).outcome)
        }

    @Test
    fun rotationIsIndependentPerModeAndSkipsTheLastExplicitChoice() {
        val rotation = ArenaSelectionPolicy()
        val other = GameModeId(ContentId(Namespace("test"), "other"))

        assertEquals(arenas.first(), rotation.select(mode, arenas))
        assertEquals(arenas.first(), rotation.select(other, arenas))
        rotation.selected(mode, arenas[1])

        assertEquals(arenas.last(), rotation.select(mode, arenas))
        assertEquals(arenas.first(), rotation.select(mode, arenas))
        assertEquals(arenas[1], rotation.select(other, arenas))
        assertEquals(arenas[1], rotation.select(other, listOf(arenas[1])))
        assertThrows<IllegalStateException> { rotation.select(mode, emptyList()) }
    }

    @Test
    fun serializesCommandsAndRevalidatesOldSnapshots() =
        runTest {
            val manager = manager()
            val session = manager.start(mode)
            val updates = mutableListOf<Long>()
            val observer = session.observe { updates += it.revision() }
            val original = session.snapshot()
            val input = session.input(Input.INCREMENT)
            val first = session.submit(input)
            val duplicate = session.submit(input)
            val rejected = session.submit(session.input(Input.REJECT))
            val next = session.submit(session.input(Input.INCREMENT))

            assertEquals(Receipt(Outcome.ACCEPTED, 1), first.await())
            assertEquals(Receipt(Outcome.DUPLICATE, 1), duplicate.await())
            assertEquals(Receipt(Outcome.REJECTED, 1), rejected.await())
            assertEquals(Receipt(Outcome.ACCEPTED, 2), next.await())
            assertEquals(0L, original.revision())
            yield()
            observer.close()

            assertEquals(listOf(0L, 1L, 2L), updates)

            manager.close()
        }

    @Test
    fun replacementStopsOldSessionBeforeStartingAndRejectsLateCommands() =
        runTest {
            val manager = manager()
            val first = manager.start(mode, arenas[0])
            val late = first.input(Input.INCREMENT)
            val second = manager.start(mode)
            manager.end(late.session, "late")

            assertSame(second, manager.active())
            assertEquals(Outcome.CLOSED, first.submit(late).await().outcome)
            assertEquals(Outcome.STALE, second.submit(late).await().outcome)
            manager.end(second.snapshot().session(), "done")
            manager.end(second.snapshot().session(), "again")

            assertNull(manager.active())
            assertEquals(
                listOf("start:first", "end:first:replaced", "start:second", "end:second:done"),
                log
            )
        }

    @Test
    fun orderedEffectsReturnThroughMailbox() =
        runTest {
            val manager = manager()
            val session = manager.start(mode)
            val published = CompletableDeferred<Unit>()
            session.observe { if (it.revision() == 2L) published.complete(Unit) }
            session.submit(session.input(Input.EMIT)).await()
            published.await()

            assertEquals(listOf("start:first", "1:0:FIRST", "1:1:SECOND"), log)

            manager.close()
        }

    @Test
    fun independentTargetsCanOverlapWithoutPassingAnOrderedEffect() =
        runTest {
            val manager = manager()
            val session = manager.start(mode)
            session.send(Input.TRANSFER, token)
            started.await()
            session.send(Input.DISPLAY, token)
            session.send(Input.DISPLAY, other)
            session.send(Input.EMIT)
            session.send(Input.DISPLAY, other)
            testScheduler.runCurrent()

            assertEquals(listOf("start:first", "1:0:TRANSFER", "3:0:DISPLAY"), log)

            clock.advance(20)
            testScheduler.runCurrent()
            assertEquals(
                listOf("2:0:DISPLAY", "4:0:FIRST", "4:1:SECOND", "5:0:DISPLAY"),
                log.drop(3)
            )
            manager.close()
        }

    @Test
    fun leavingInvalidatesQueuedWorkAndReleasesUnrelatedBarriers() =
        runTest {
            val manager = manager()
            val session = manager.start(mode)
            session.send(Input.TRANSFER, token)
            started.await()
            session.send(Input.DISPLAY, token)
            session.send(Input.EMIT)
            session.send(Input.LEAVE)
            testScheduler.runCurrent()

            assertTrue(cancelled.isCompleted)
            assertEquals(listOf("start:first", "1:0:TRANSFER", "3:0:FIRST", "3:1:SECOND"), log)
            manager.close()
        }

    @Test
    fun lifecycleAdmissionWaitsForEffectSpaceWithoutBlockingPhaseCancellation() =
        runTest {
            val manager = manager()
            val session = manager.start(mode)
            assertEquals(Outcome.ACCEPTED, session.send(Input.BURST).outcome)
            started.await()
            val waiting = async { manager.deliverLifecycle(session, Input.EMIT) }
            testScheduler.runCurrent()
            assertFalse(waiting.isCompleted)
            assertEquals(Outcome.BUSY, session.send(Input.EMIT).outcome)
            assertEquals(Outcome.ACCEPTED, session.send(Input.NEXT).outcome)
            assertEquals(Outcome.ACCEPTED, waiting.await().outcome)
            testScheduler.runCurrent()
            assertEquals(1, log.count { it.endsWith(":FIRST") })
            assertSame(session, manager.active())
            manager.close()
        }

    @Test
    fun overloadedCommandsCanBeRetriedAndSlowObserversKeepTheLatestSnapshot() =
        runTest {
            val manager = manager()
            val session = manager.start(mode)
            val revisions = mutableListOf<Long>()
            val pending = List(1100) { session.prepare(Input.INCREMENT) }
            val results = pending.map(session::submit)
            session.observe { revisions += it.revision() }
            testScheduler.runCurrent()

            val outcomes = results.map { it.await().outcome }
            val accepted = outcomes.count { it == Outcome.ACCEPTED }
            assertTrue(accepted in 1 until results.size)
            assertTrue(outcomes.drop(accepted).all { it == Outcome.BUSY })
            assertEquals(0L, revisions.first())
            assertEquals(accepted.toLong(), revisions.last())
            assertTrue(revisions.size < accepted)
            assertTrue(revisions.zipWithNext().all { (a, b) -> a < b })
            assertEquals(Outcome.ACCEPTED, session.send(pending.last()).outcome)
            manager.close()
        }

    @Test
    fun rejectionFloodDoesNotPreventAnAcceptedTransition() =
        runTest {
            val manager = manager()
            val session = manager.start(mode)
            val rejected = session.prepare(Input.REJECT)
            session.send(rejected)
            repeat(4095) { session.send(Input.REJECT) }

            assertEquals(Receipt(Outcome.BUSY, 0), session.send(Input.REJECT))
            assertEquals(Receipt(Outcome.ACCEPTED, 1), session.send(Input.INCREMENT))
            assertEquals(Receipt(Outcome.STALE, 1), session.send(rejected))
            assertEquals(Receipt(Outcome.REJECTED, 1), session.send(Input.REJECT))
            manager.close()
        }

    @Test
    fun expiredEnvelopesCannotReplayAfterEviction() =
        runTest {
            val manager = manager()
            val session = manager.start(mode)
            val first = session.prepare(Input.INCREMENT)
            session.send(first)
            repeat(4096) { session.send(Input.INCREMENT) }

            assertEquals(Receipt(Outcome.STALE, 4097), session.send(first))
            assertEquals(Receipt(Outcome.ACCEPTED, 4098), session.send(Input.INCREMENT))
            manager.close()
        }

    @Test
    fun phaseChangeCancelsOutstandingWorkAndInvalidatesTokens() =
        runTest {
            val manager = manager()
            val session = manager.start(mode)
            val oldPhase = session.snapshot().phase()
            session.submit(session.input(Input.SUSPEND)).await()
            started.await()
            session.submit(session.input(Input.NEXT)).await()

            assertTrue(cancelled.isCompleted)
            assertEquals(0, clock.metrics().subscriptions)

            val cmd = session.input(Input.INCREMENT)

            assertEquals(Outcome.STALE, session.submit(cmd.copy(phase = oldPhase)).await().outcome)

            val staleToken = token.copy(connection = UUID.randomUUID())
            val staleInput = cmd.copy(participation = staleToken)

            assertEquals(
                Outcome.STALE,
                session.submit(staleInput).await().outcome
            )

            session.submit(session.input(Input.LEAVE)).await()

            assertEquals(
                Outcome.STALE,
                session.submit(cmd.copy(participation = token)).await().outcome
            )

            manager.close()
        }

    @Test
    fun failureClosesPendingRequestsAndReleasesSlot() =
        runTest {
            val manager = manager()
            val session = manager.start(mode)
            val failure = session.submit(session.input(Input.FAIL))
            val queued = session.submit(session.input(Input.INCREMENT))
            assertThrows<IllegalStateException> { failure.await() }
            assertEquals(Outcome.CLOSED, queued.await().outcome)
            assertNull(manager.active())
            manager.start(mode)

            manager.close()

            assertEquals(
                listOf(
                    "start:first",
                    "end:first:failed",
                    "start:second",
                    "end:second:shutdown"
                ),
                log
            )
        }

    @Test
    fun failedStartupCleansResourcesWithoutPublishing() =
        runTest {
            val manager = manager(failStart = true)
            assertThrows<IllegalStateException> { manager.start(mode) }
            assertNull(manager.active())
            assertEquals(listOf("start:first", "end:first:failed"), log)
        }

    @Test
    fun failedStartupPreservesBothFailures() = runTest {
        val manager = manager(failStart = true, failEnd = true)
        val failure = assertThrows<IllegalStateException> { manager.start(mode) }

        assertEquals("startup failed", failure.message)
        assertEquals("cleanup failed", failure.suppressed.single().message)
        assertNull(manager.active())
    }

    @Test
    fun concurrentStartsSerializeAndUnloadingCancelsSessionWork() =
        runTest {
            val manager = manager()
            val requests = List(3) { async { manager.start(mode) } }
            val sessions = requests.awaitAll()
            val last = sessions.last()

            assertSame(last, manager.active())
            assertEquals(3, sessions.map { it.snapshot().session() }.distinct().size)
            last.submit(last.input(Input.SUSPEND)).await()
            started.await()
            manager.unregister(mode)

            assertTrue(cancelled.isCompleted)
            assertEquals(0, clock.metrics().subscriptions)
            assertNull(manager.active())
            assertThrows<IllegalArgumentException> { manager.start(mode) }
        }

    @Test
    fun leavingCancelsParticipantEffectsWithoutEndingThePhase() =
        runTest {
            val manager = manager()
            val session = manager.start(mode)
            val phase = session.snapshot().phase()
            session.submit(session.input(Input.SUSPEND).copy(participation = token)).await()
            started.await()
            session.submit(session.input(Input.LEAVE)).await()

            assertTrue(cancelled.isCompleted)
            assertEquals(0, clock.metrics().subscriptions)
            assertEquals(phase, session.snapshot().phase())
            assertEquals(
                Outcome.ACCEPTED,
                session.submit(session.input(Input.INCREMENT)).await().outcome
            )

            manager.close()
        }

    @Test
    fun cleanupFailureAbortsReplacement() =
        runTest {
            val manager = manager(failEnd = true)
            manager.start(mode)
            assertThrows<IllegalStateException> { manager.start(mode) }
            assertNull(manager.active())
            assertEquals(listOf("start:first", "end:first:replaced"), log)
        }

    @Test
    fun invalidTargetLeavesActiveGameRunning() =
        runTest {
            val manager = manager()
            val session = manager.start(mode)
            assertThrows<IllegalArgumentException> { manager.start(mode, ArenaId("missing")) }
            assertSame(session, manager.active())

            manager.close()
        }

    @Test
    fun concurrentProducersReceiveDistinctCommitRevisions() =
        runTest {
            val manager = manager()
            val session = manager.start(mode)
            val requests = List(100) {
                async(Dispatchers.Default) {
                    session.submit(session.input(Input.INCREMENT))
                            .await()
                }
            }
            assertEquals((1L..100L).toList(), requests.awaitAll().map { it.revision }.sorted())
            assertEquals(0, manager.metrics()?.depth)

            manager.close()
        }

}
