package top.ourisland.creepersiarena.core.game.regeneration

import top.ourisland.creepersiarena.game.api.GameSessionId
import top.ourisland.creepersiarena.game.api.player.Connection

internal class Rest {

    private var ticks = 0
    private var connection: Connection? = null
    private var game: GameSessionId? = null

    fun advance(
        player: Connection,
        match: GameSessionId,
        stages: List<RegenerationStage>,
    ): RegenerationStage? {
        if (player != connection || match != game) {
            connection = player
            game = match
            ticks = 0
        }
        ticks++
        return stages.firstOrNull { it.tick() == ticks }
    }

}
