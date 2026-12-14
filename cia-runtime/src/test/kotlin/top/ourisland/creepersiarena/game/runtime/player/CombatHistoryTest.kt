package top.ourisland.creepersiarena.game.runtime.player

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import top.ourisland.creepersiarena.api.game.death.DeathMessageLabel.*
import top.ourisland.creepersiarena.game.api.Participation
import top.ourisland.creepersiarena.game.api.PlayerId
import java.util.*

class CombatHistoryTest {

    private fun participant() =
        Participation(
            PlayerId(UUID.randomUUID()),
            UUID.randomUUID(),
            UUID.randomUUID()
        )

    @Test
    fun shutdownConsumesTheVictimsStreakAndSelfKillsNeverAwardCredit() {
        val leader = participant()
        var history = CombatHistory()
        listOf(FIRST_BLOOD, DOUBLE_KILL, TRIPLE_KILL).forEach {
            val (next, result) = history.death(
                participant(),
                true,
                PlayerAction.Death(leader)
            )
            assertEquals(it, result.label)
            history = next
        }
        val challenger = participant()
        val (next, result) = history.death(
            leader,
            true,
            PlayerAction.Death(challenger)
        )
        assertEquals(SHUTDOWN, result.label)
        assertEquals(3, result.endedStreak)
        assertEquals(0, next.streak(leader))

        val (after, suicide) = next.death(
            challenger,
            true,
            PlayerAction.Death(challenger)
        )
        assertNull(suicide.killer)
        assertEquals(SUICIDE, suicide.label)
        assertEquals(0, after.streak(challenger))
    }

    @Test
    fun streakExpiresAfterTheLastEligibleLogicalSecond() {
        val killer = participant()
        var history = CombatHistory().death(
            participant(),
            true,
            PlayerAction.Death(killer)
        ).first
        repeat(60) { history = history.advance() }
        assertEquals(1, history.streak(killer))
        assertEquals(0, history.advance().streak(killer))
    }

}
