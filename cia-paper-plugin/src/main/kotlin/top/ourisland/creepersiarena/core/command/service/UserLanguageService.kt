package top.ourisland.creepersiarena.core.command.service

import org.bukkit.entity.Player
import org.slf4j.Logger
import top.ourisland.creepersiarena.core.database.JdbcDatabaseService
import top.ourisland.creepersiarena.core.database.PlayerRepository
import top.ourisland.creepersiarena.core.player.PlayerDataParticipant
import top.ourisland.creepersiarena.core.player.PlayerDataService
import java.util.*
import java.util.concurrent.ConcurrentHashMap

class UserLanguageService(
    private val logger: Logger,
    private val database: JdbcDatabaseService,
    playerData: PlayerDataService,
) : PlayerDataParticipant {

    private val players = PlayerRepository(database)
    private val languages = ConcurrentHashMap<UUID, String>()

    init {
        playerData.registerParticipant(this)
    }

    override fun load(playerId: UUID) {
        val language = players.language(playerId)
        languages.compute(playerId) { _, _ -> language }
    }

    override fun unload(playerId: UUID) {
        languages.remove(playerId)
    }

    fun getOrNull(player: Player?): String? =
        player?.let { languages[it.uniqueId] }?.takeUnless { it.isBlank() }?.trim()

    fun set(player: Player?, language: String?) {
        val id = player?.uniqueId ?: return
        val value = language?.takeUnless { it.isBlank() }?.trim()
        val write = database.runAsync { players.setLanguage(id, value) }
        write.whenComplete { _, failure ->
            if (failure != null) logger.warn(
                "[PlayerProfile] Failed to save language for {}",
                id,
                failure
            )
        }
        if (!write.isCompletedExceptionally) languages.compute(id) { _, _ -> value }
    }

}
