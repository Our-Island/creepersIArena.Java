package top.ourisland.creepersiarena.core.game.regeneration

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import top.ourisland.creepersiarena.api.game.GameSession
import top.ourisland.creepersiarena.api.game.mode.GameModeId
import top.ourisland.creepersiarena.api.game.player.PlayerSession
import top.ourisland.creepersiarena.api.testsupport.TestBukkit.player
import top.ourisland.creepersiarena.game.runtime.ScaledTickAccumulator
import java.util.*

class RestTest {

    @Test
    fun acceleratedRestVisitsStagesInOrderAndCannotCrossParticipationBoundaries() {
        val rest = Rest()
        val player = player(UUID.randomUUID())
        val session = PlayerSession(player)
        val game = GameSession(GameModeId.parse("cia:battle"), null)
        val stages = RegenerationConfig.defaults().stages()
        val clock = ScaledTickAccumulator()
        val fired = buildList {
            repeat(8) {
                repeat(clock.regenerationSteps(2.5, 3.0, 8)) {
                    rest.advance(session, game, stages)?.let { add(it.tick()) }
                }
            }
        }
        assertEquals(listOf(20, 40, 60), fired)
        val next = PlayerSession(player)
        repeat(19) { assertNull(rest.advance(next, game, stages)) }
        val rotation = GameSession(game.mode(), null)
        repeat(19) { assertNull(rest.advance(next, rotation, stages)) }
        assertEquals(20, rest.advance(next, rotation, stages)?.tick())
    }

}
