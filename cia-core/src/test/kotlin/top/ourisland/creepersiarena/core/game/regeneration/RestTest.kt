package top.ourisland.creepersiarena.core.game.regeneration

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import top.ourisland.creepersiarena.game.api.GameSessionId
import top.ourisland.creepersiarena.game.api.PlayerId
import top.ourisland.creepersiarena.game.api.player.Connection
import top.ourisland.creepersiarena.game.runtime.ScaledTickAccumulator
import java.util.*

class RestTest {

    @Test
    fun acceleratedRestVisitsStagesInOrderAndCannotCrossParticipationBoundaries() {
        val rest = Rest()
        val player = PlayerId(UUID.randomUUID())
        val session = Connection(player, UUID.randomUUID())
        val game = GameSessionId(UUID.randomUUID())
        val stages = RegenerationConfig.defaults().stages()
        val clock = ScaledTickAccumulator()
        val fired = buildList {
            repeat(8) {
                repeat(clock.regenerationSteps(2.5, 3.0, 8)) {
                    rest.advance(session.copy(), game.copy(), stages)?.let { add(it.tick()) }
                }
            }
        }
        assertEquals(listOf(20, 40, 60), fired)
        val next = Connection(player, UUID.randomUUID())
        repeat(19) { assertNull(rest.advance(next, game, stages)) }
        val rotation = GameSessionId(UUID.randomUUID())
        repeat(19) { assertNull(rest.advance(next, rotation, stages)) }
        assertEquals(20, rest.advance(next, rotation, stages)?.tick())
    }

}
