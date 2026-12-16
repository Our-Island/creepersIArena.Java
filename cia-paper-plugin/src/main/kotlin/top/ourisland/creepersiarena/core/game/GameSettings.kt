package top.ourisland.creepersiarena.core.game

import top.ourisland.creepersiarena.api.ability.CoreAbilities
import top.ourisland.creepersiarena.core.ability.AbilityService
import top.ourisland.creepersiarena.core.ability.disabledRespawn
import top.ourisland.creepersiarena.core.config.ConfigManager
import top.ourisland.creepersiarena.core.game.arena.ArenaManager
import top.ourisland.creepersiarena.core.game.lobby.LobbyService
import top.ourisland.creepersiarena.core.job.JobManager
import top.ourisland.creepersiarena.game.api.Creation
import top.ourisland.creepersiarena.game.api.player.PlayerSettings
import top.ourisland.creepersiarena.paper.api.ModeSettings
import top.ourisland.creepersiarena.paper.api.SessionSettings
import top.ourisland.creepersiarena.paper.api.point

class GameSettings(
    private val config: ConfigManager,
    private val arenas: ArenaManager,
    private val lobbies: LobbyService,
    private val jobs: JobManager,
    private val abilities: AbilityService,
) : SessionSettings {

    override fun resolve(creation: Creation): ModeSettings {
        val arena = requireNotNull(arenas[creation.arena]) {
            "Unknown arena: ${creation.arena}"
        }
        require(arena.type == creation.mode) {
            "Arena ${arena.id} belongs to ${arena.type}, expected ${creation.mode}"
        }
        val global = config.globalConfig
        val players = PlayerSettings(
            hub = lobbies.lobbyAnchor("hub").point(),
            death = lobbies.lobbyAnchor("death").point(),
            arena = arena.anchor.point(),
            leaveSeconds = global.game.leaveDelaySeconds.coerceAtLeast(0),
            jobsPerPage = global.ui.lobby.jobsPerPage.coerceAtLeast(1),
            jobs = jobs.allJobIds,
            abilities = abilities.rules(creation),
            disabledRespawn = abilities.config(CoreAbilities.RESPAWN_COUNTDOWN).disabledRespawn(),
        )
        return ModeSettings(global, arena, players)
    }

}
