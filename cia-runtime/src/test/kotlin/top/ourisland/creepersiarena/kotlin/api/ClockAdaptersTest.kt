package top.ourisland.creepersiarena.kotlin.api

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.slf4j.helpers.NOPLogger.NOP_LOGGER
import top.ourisland.creepersiarena.game.api.GameSeconds
import top.ourisland.creepersiarena.game.api.GameTicks
import top.ourisland.creepersiarena.game.runtime.LogicalClock
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.async
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest

class ClockAdaptersTest {

    @Test
    fun slowCollectorReceivesEveryDeadlineAfterCatchUp() =
        runTest {
            val clock = LogicalClock(NOP_LOGGER)
            val ticks = async(start = CoroutineStart.UNDISPATCHED) {
                clock.pulses(GameSeconds(1)).take(3).toList()
            }

            clock.pulse(3.0, 3) {}

            assertEquals(
                listOf(
                    GameTicks(20),
                    GameTicks(40),
                    GameTicks(60)
                ),
                ticks.await()
            )
            assertEquals(0, clock.metrics().subscriptions)
        }

    @Test
    fun cancellationRemovesWaitersAndShutdownEndsCollection() =
        runTest {
            val clock = LogicalClock(NOP_LOGGER)
            val deadline = clock.deadline(GameSeconds(2))
            val waiter = launch(start = CoroutineStart.UNDISPATCHED) {
                clock.waitUntil(deadline)
            }
            val collector = launch(start = CoroutineStart.UNDISPATCHED) {
                clock.pulses(GameSeconds(1)).collect {}
            }

            assertEquals(2, clock.metrics().subscriptions)
            waiter.cancelAndJoin()
            assertEquals(1, clock.metrics().subscriptions)

            clock.close()
            collector.join()
            assertTrue(collector.isCancelled)
            assertEquals(0, clock.metrics().subscriptions)
        }

}
