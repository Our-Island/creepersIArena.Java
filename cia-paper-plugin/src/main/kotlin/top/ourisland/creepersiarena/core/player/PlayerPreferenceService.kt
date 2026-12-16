package top.ourisland.creepersiarena.core.player

import org.bukkit.entity.Player
import org.slf4j.Logger
import top.ourisland.creepersiarena.core.database.JdbcDatabaseService
import top.ourisland.creepersiarena.core.player.PlayerPreferenceRepository.PlayerPreferences
import java.util.*
import java.util.concurrent.ConcurrentHashMap

class PlayerPreferenceService(
    private val logger: Logger,
    private val database: JdbcDatabaseService,
) : PlayerDataParticipant {

    private val repository = PlayerPreferenceRepository(database)
    private val preferences = ConcurrentHashMap<UUID, PlayerPreferences>()

    override fun load(playerId: UUID) {
        preferences.putIfAbsent(playerId, repository.load(playerId))
    }

    override fun unload(playerId: UUID) {
        preferences.remove(playerId)
    }

    override fun flushAll() {
        database.runTransactionWork { connection ->
            for ((player, value) in preferences)
                repository.save(connection, player, value)
        }
    }

    private fun preferences(player: Player?) =
        player?.let { preferences[it.uniqueId] } ?: PlayerPreferenceRepository.DEFAULTS

    fun particlesEnabled(player: Player?) =
        preferences(player).particlesEnabled

    fun particlesEnabled(player: Player?, enabled: Boolean) =
        update(player) { it.copy(particlesEnabled = enabled) }

    fun scoreboardEnabled(player: Player?) =
        preferences(player).scoreboardEnabled

    fun scoreboardEnabled(player: Player?, enabled: Boolean) =
        update(player) { it.copy(scoreboardEnabled = enabled) }

    private fun update(player: Player?, change: (PlayerPreferences) -> PlayerPreferences) {
        val id = player?.uniqueId ?: return
        val value = change(preferences(player))
        val write = database
                .transaction {
                    repository.save(
                        it,
                        id,
                        value
                    )
                }
        write.whenComplete { _, failure ->
            if (failure != null) logger.warn("[PlayerPreference] Failed to save {}", id, failure)
        }
        if (!write.isCompletedExceptionally) preferences[id] = value
    }

    fun reset(player: Player?) {
        val id = player?.uniqueId ?: return
        val write = database
                .runAsync { repository.delete(id) }
                .whenComplete { _, failure ->
                    if (failure != null) logger.warn(
                        "[PlayerPreference] Failed to reset {}",
                        id,
                        failure
                    )
                }
        if (!write.isCompletedExceptionally) preferences.remove(id)
    }

}
