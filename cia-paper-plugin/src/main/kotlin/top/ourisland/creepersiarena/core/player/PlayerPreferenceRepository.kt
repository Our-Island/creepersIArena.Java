package top.ourisland.creepersiarena.core.player

import top.ourisland.creepersiarena.core.database.JdbcDatabaseService
import java.sql.Connection
import java.time.Instant
import java.util.UUID

class PlayerPreferenceRepository(private val database: JdbcDatabaseService) {

    fun load(playerId: UUID?): PlayerPreferences {
        database.connection().use { connection ->
            return load(connection, playerId)
        }
    }

    fun load(connection: Connection, playerId: UUID?): PlayerPreferences {
        if (playerId == null) return DEFAULTS
        val table = database.names.playerPreferences
        connection.prepareStatement(
            "SELECT particles_enabled, scoreboard_enabled FROM $table WHERE player_uuid = ?",
        ).use {
            it.setString(1, playerId.toString())
            it.executeQuery().use { rs ->
                return when {
                    !rs.next() -> DEFAULTS
                    else -> PlayerPreferences(
                        rs.getBoolean(1),
                        rs.getBoolean(2)
                    )
                }
            }
        }
    }

    fun save(playerId: UUID?, preferences: PlayerPreferences?) {
        database.connection().use { connection ->
            save(connection, playerId, preferences)
        }
    }

    fun save(
        connection: Connection?,
        playerId: UUID?,
        preferences: PlayerPreferences?,
    ) {
        if (connection == null || playerId == null) return
        val actual = if (preferences == null) DEFAULTS else preferences
        val table = database.names.playerPreferences
        val uuid = playerId.toString()
        val now = Instant.now().toEpochMilli()
        connection.prepareStatement("DELETE FROM $table WHERE player_uuid = ?").use { delete ->
            delete.setString(1, uuid)
            delete.executeUpdate()
        }
        connection.prepareStatement(
            "INSERT INTO $table (player_uuid, particles_enabled, scoreboard_enabled, " +
                    "updated_at) VALUES (?, ?, ?, ?)",
        ).use { insert ->
            insert.setString(1, uuid)
            insert.setBoolean(2, actual.particlesEnabled)
            insert.setBoolean(3, actual.scoreboardEnabled)
            insert.setLong(4, now)
            insert.executeUpdate()
        }
    }

    fun delete(playerId: UUID?) {
        database.connection().use { connection ->
            delete(connection, playerId)
        }
    }

    fun delete(connection: Connection?, playerId: UUID?) {
        if (connection == null || playerId == null) return
        val table = database.names.playerPreferences
        connection.prepareStatement("DELETE FROM $table WHERE player_uuid = ?").use { statement ->
            statement.setString(1, playerId.toString())
            statement.executeUpdate()
        }
    }

    data class PlayerPreferences(
        val particlesEnabled: Boolean,
        val scoreboardEnabled: Boolean,
    )

    companion object {

        val DEFAULTS: PlayerPreferences = PlayerPreferences(
            particlesEnabled = true,
            scoreboardEnabled = true
        )

    }

}
