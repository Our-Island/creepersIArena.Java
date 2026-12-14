package top.ourisland.creepersiarena.game.runtime

import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test
import top.ourisland.creepersiarena.api.game.mutation.MutationId

class MutationTimerTest {

    @Test
    fun weightedDrawUsesRegistrationOrderAndEvaluatesEachCandidateOnce() {
        val candidates = listOf(0, 2, -1, 3)
        val draws = (0..4).map { ticket ->
            val visited = mutableListOf<Int>()
            val selected = MutationTimer.select(candidates, { it.also(visited::add) }) {
                assertEquals(5, it)
                ticket
            }
            assertEquals(candidates, visited)
            selected
        }
        assertEquals(listOf(2, 2, 3, 3, 3), draws)
        assertNull(MutationTimer.select(listOf(0, -1), { it }) { error("Empty draw") })
    }

    @Test
    fun nudgesAndFailedRollsKeepIdleAndActiveTimeSeparate() {
        val timer = MutationTimer()
        timer.advance(6000)
        timer.failedRoll(500)
        timer.advance(1)
        assertEquals(501, timer.idle)
        timer.start(MutationId.parse("cia:example"), 5)
        assertEquals(0, timer.idle)
        assertFalse(timer.advance(1))
        assertEquals(4, timer.remaining)
        assertTrue(timer.advance(timer.steps(9.5, 6)))
        assertEquals(0, timer.remaining)
        timer.reset()
        assertFalse(timer.active)
        assertEquals(1, timer.steps(1.5, 6))
        assertEquals(2, timer.steps(1.5, 6))
        listOf(0.1, -1.0, Double.NaN, Double.POSITIVE_INFINITY).forEach {
            assertEquals(1.0, MutationTimer.scale(it))
        }
    }

}
