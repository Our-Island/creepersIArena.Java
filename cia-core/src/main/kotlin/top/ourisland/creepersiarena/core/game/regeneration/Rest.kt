package top.ourisland.creepersiarena.core.game.regeneration

import top.ourisland.creepersiarena.api.game.GameSession
import top.ourisland.creepersiarena.api.game.player.PlayerSession

internal class Rest {

    private var ticks = 0
    private var session: PlayerSession? = null
    private var game: GameSession? = null

    fun advance(
        player: PlayerSession,
        match: GameSession,
        stages: List<RegenerationStage>,
    ): RegenerationStage? {
        if (player !== session || match !== game) {
            session = player
            game = match
            ticks = 0
        }
        ticks++
        return stages.firstOrNull { it.tick() == ticks }
    }

}
