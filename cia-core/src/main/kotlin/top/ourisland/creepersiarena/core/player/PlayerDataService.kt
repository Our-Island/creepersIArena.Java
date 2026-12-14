package top.ourisland.creepersiarena.core.player

import org.slf4j.Logger
import top.ourisland.creepersiarena.core.database.JdbcDatabaseService
import top.ourisland.creepersiarena.core.database.PlayerRepository
import java.util.*
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArrayList

class PlayerDataService(
    private val logger: Logger,
    private val database: JdbcDatabaseService,
) {

    private class Connection {

        @Volatile
        var loaded = false

    }

    private val players = PlayerRepository(database)
    private val connections = ConcurrentHashMap<UUID, Connection>()
    private val participants = CopyOnWriteArrayList<PlayerDataParticipant>()

    fun registerParticipant(participant: PlayerDataParticipant?) {
        if (participant != null)
            participants.addIfAbsent(participant)
    }

    fun loaded(playerId: UUID?): Boolean =
        playerId != null && connections[playerId]?.loaded == true

    @Synchronized
    fun loadAsync(playerId: UUID?, playerName: String?) {
        if (playerId == null) return
        val connection = Connection()
        if (connections.putIfAbsent(playerId, connection) != null) return

        database
                .runAsync {
                    players.touch(playerId, playerName)
                    participants.forEach {
                        if (connections[playerId] !== connection)
                            return@runAsync
                        it.load(playerId)
                    }
                    connection.loaded = true
                }
                .whenComplete { _, failure ->
                    if (failure != null) {
                        connections.remove(playerId, connection)
                        logger.warn("[PlayerData] Failed to load {}", playerId, failure)
                    }
                }
    }

    @Synchronized
    fun saveAndUnloadAsync(playerId: UUID?) {
        if (playerId == null) return
        connections.remove(playerId)
        database
                .runAsync {
                    participants.forEach { it.unload(playerId) }
                }
                .whenComplete { _, failure ->
                    if (failure != null)
                        logger.warn("[PlayerData] Failed to unload {}", playerId, failure)
                }
    }

    fun flushDirtyAsync() {
        database
                .runAsync(::flushParticipants)
                .whenComplete { _, failure ->
                    if (failure != null) logger.warn(
                        "[PlayerData] Failed to flush participant data",
                        failure
                    )
                }
    }

    fun flushParticipants() {
        var failure: Exception? = null
        participants.forEach {
            try {
                it.flushAll()
            } catch (error: Exception) {
                if (failure == null) failure = error else failure.addSuppressed(error)
            }
        }
        failure?.let { throw it }
    }

}
