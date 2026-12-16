package top.ourisland.creepersiarena.core.player

import top.ourisland.creepersiarena.core.database.JdbcDatabaseService
import java.sql.Connection
import java.time.Instant
import java.util.*

class PlayerRepository(private val database: JdbcDatabaseService) {

    fun touch(playerId: UUID?, name: String?) {
        if (playerId == null) return
        database.connection().use {
            touch(it, playerId, name)
        }
    }

    fun touch(connection: Connection?, playerId: UUID?, name: String?) {
        if (connection == null || playerId == null) return
        val now = Instant.now().toEpochMilli()
        val uuid = playerId.toString()
        val table = database.names.players
        if (exists(connection, uuid, table)) {
            connection.prepareStatement(
                "UPDATE $table SET last_name = COALESCE(?, last_name), " +
                        "last_seen_at = ? WHERE player_uuid = ?",
            ).use {
                it.setString(1, name)
                it.setLong(2, now)
                it.setString(3, uuid)
                it.executeUpdate()
            }
            return
        }
        connection.prepareStatement(
            "INSERT INTO $table (player_uuid, last_name, language, first_seen_at, " +
                    "last_seen_at) VALUES (?, ?, ?, ?, ?)",
        ).use {
            it.setString(1, uuid)
            it.setString(2, name)
            it.setString(3, null)
            it.setLong(4, now)
            it.setLong(5, now)
            it.executeUpdate()
        }
    }

    private fun exists(
        connection: Connection,
        uuid: String,
        table: String
    ): Boolean {
        connection.prepareStatement(
            "SELECT player_uuid FROM $table WHERE player_uuid = ?",
        ).use {
            it.setString(1, uuid)
            it.executeQuery().use {
                return it.next()
            }
        }
    }

    fun language(playerId: UUID?): String? {
        if (playerId == null) return null
        val table = database.names.players
        database.connection().use {
            it.prepareStatement(
                "SELECT language FROM $table WHERE player_uuid = ?",
            ).use { st ->
                st.setString(1, playerId.toString())
                st.executeQuery().use { rs ->
                    if (!rs.next()) return null
                    val out = rs.getString(1)
                    return if (out == null || out.isBlank()) null else out.trim()
                }
            }
        }
    }

    fun setLanguage(playerId: UUID?, language: String?) {
        if (playerId == null) return
        val table = database.names.players
        database.connection().use { connection ->
            touch(connection, playerId, null)
            connection.prepareStatement(
                "UPDATE $table SET language = ?, last_seen_at = ? WHERE player_uuid = ?",
            ).use { st ->
                st.setString(
                    1,
                    if (language.isNullOrBlank()) null else language.trim(),
                )
                st.setLong(2, Instant.now().toEpochMilli())
                st.setString(3, playerId.toString())
                st.executeUpdate()
            }
        }
    }

}
