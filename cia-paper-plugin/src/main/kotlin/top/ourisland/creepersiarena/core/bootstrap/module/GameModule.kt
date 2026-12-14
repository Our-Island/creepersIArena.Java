package top.ourisland.creepersiarena.core.bootstrap.module

import top.ourisland.creepersiarena.core.ability.AbilityService
import top.ourisland.creepersiarena.core.bootstrap.BootstrapRuntime
import top.ourisland.creepersiarena.core.bootstrap.IBootstrapModule
import top.ourisland.creepersiarena.core.bootstrap.StageTask
import top.ourisland.creepersiarena.core.bootstrap.annotation.CiaBootstrapModule
import top.ourisland.creepersiarena.core.config.ConfigManager
import top.ourisland.creepersiarena.core.game.GameSettings
import top.ourisland.creepersiarena.core.game.arena.ArenaManager
import top.ourisland.creepersiarena.core.game.lobby.LobbyService
import top.ourisland.creepersiarena.core.job.JobManager
import top.ourisland.creepersiarena.paper.api.SessionSettings

@CiaBootstrapModule(name = "game", order = 1000)
class GameModule : IBootstrapModule {

    override fun install(rt: BootstrapRuntime): StageTask = StageTask.of(
        {
            val settings = GameSettings(
                rt.requireService(ConfigManager::class.java),
                rt.requireService(ArenaManager::class.java),
                rt.requireService(LobbyService::class.java),
                rt.requireService(JobManager::class.java),
                rt.requireService(AbilityService::class.java),
            )
            rt.putService(SessionSettings::class.java, settings)
        },
        "Loading game settings...",
        "Game settings loaded.",
    )

}
