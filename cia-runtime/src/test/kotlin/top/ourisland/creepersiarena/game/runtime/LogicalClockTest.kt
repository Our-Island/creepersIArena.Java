package top.ourisland.creepersiarena.game.runtime

import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.slf4j.helpers.NOPLogger.NOP_LOGGER
import top.ourisland.creepersiarena.game.api.GameSeconds
import top.ourisland.creepersiarena.game.api.GameTicks
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TestTimeSource
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.future.await
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest

private class FakeGameClock(val clock: LogicalClock = LogicalClock(NOP_LOGGER)) {

    fun advance(ticks: Int) =
        repeat(ticks) { clock.advance(1) }

}

class LogicalClockTest {

    @Test
    fun slowServerPulsesOnlyAffectMetrics() {
        val time = TestTimeSource()
        val clock = LogicalClock(NOP_LOGGER, time)

        clock.pulse(1.0, 5) {}
        time += 4.seconds
        clock.pulse(1.0, 5) {}

        assertEquals(1L, clock.metrics().latePulses)
        assertEquals(GameTicks(40), clock.now())
    }

    @Test
    fun keepsWholeAndFractionalBacklogAcrossScaleChanges() {
        val clock = ScaledTickAccumulator()

        assertEquals(1, clock.steps(1.0, 1))
        assertEquals(0, clock.steps(0.5, 1))
        assertEquals(2, clock.steps(4.75, 2))
        assertEquals(3.25, clock.remainder)
        assertEquals(3, clock.steps(0.5, 10))
        assertEquals(1, clock.steps(0.25, 1))

        clock.steps(4.0, 0)
        clock.reset()
        assertEquals(0, clock.steps(0.5, 1))
    }

    @Test
    fun normalizesInvalidScalesAndCapsWithoutPausingRegeneration() {
        val clock = ScaledTickAccumulator()
        val invalid = listOf(
            Double.NaN,
            Double.POSITIVE_INFINITY,
            Double.NEGATIVE_INFINITY,
            0.0,
            -2.0
        )

        invalid.forEach { assertEquals(1, clock.steps(it, -1)) }
        assertEquals(1, clock.regenerationSteps(2.0, 0.0, 4))
        assertEquals(3, clock.regenerationSteps(2.0, 2.5, 1))
        assertEquals(2.0, clock.remainder)
    }

    @Test
    fun cancellationReleasesOnlyTheOwningPhase() = runTest {
        val fake = FakeGameClock()
        val clock = fake.clock
        val session = clock.await(GameSeconds(1))
        val phase = launch(start = CoroutineStart.UNDISPATCHED) {
            clock.await(GameSeconds(1)).await()
            fail("Cancelled phase resumed")
        }

        phase.cancelAndJoin()
        assertEquals(1, clock.metrics().subscriptions)

        fake.advance(19)
        assertFalse(session.isDone)
        fake.advance(1)
        assertTrue(session.isDone)
        assertEquals(0, clock.metrics().subscriptions)
    }

    @Test
    fun rotationPreservesRemainderAndPublishesEveryIntermediateStep() {
        val clock = LogicalClock(NOP_LOGGER)
        val events = mutableListOf<Long>()

        clock.every(GameSeconds(1)) { events += it.value }.use {
            clock.pulse(0.5, 1) { fail<Unit>("Early step") }
        }
        clock.every(GameSeconds(1)) { events += it.value }.use {
            clock.pulse(2.5, 4) { events += -clock.now().value }
        }

        assertEquals(listOf(20L, -20L, 40L, -40L, 60L, -60L), events)
        assertEquals(0, clock.metrics().subscriptions)
    }

    @Test
    fun deadlinesDoNotWrapOrSurviveShutdown() {
        val clock = LogicalClock(NOP_LOGGER)
        val pending = clock.await(GameSeconds(2))
        clock.pulse(1.0, 1) {}

        assertTrue(clock.await(GameSeconds(0)).isDone)
        assertTrue(clock.awaitUntil(GameTicks(19)).isDone)
        assertThrows<ArithmeticException> { clock.deadlineAfter(GameSeconds(Long.MAX_VALUE)) }
        assertThrows<IllegalArgumentException> { clock.every(GameSeconds(0)) {} }

        clock.close()
        clock.close()
        assertTrue(pending.isCancelled)
        assertTrue(clock.awaitUntil(GameTicks(41)).isCancelled)
        assertEquals(0, clock.metrics().subscriptions)
    }

}
