package top.ourisland.creepersiarena.core.command

import top.ourisland.creepersiarena.game.api.ArenaId
import top.ourisland.creepersiarena.game.api.GameModeId

class AdminRuntimeState {

    @Volatile
    var entranceAllowed = true

    @Volatile
    var cooldownFactor = 1.0

    @Volatile
    var regenerationFactor = 1.0

    @Volatile
    var forcedNextMode: GameModeId? = null

    @Volatile
    var forcedNextArenaId: ArenaId? = null

}
