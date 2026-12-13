package top.ourisland.creepersiarena.core.game.death

import org.slf4j.LoggerFactory
import top.ourisland.creepersiarena.api.game.GameSession
import top.ourisland.creepersiarena.api.game.death.DeathCauseId
import top.ourisland.creepersiarena.api.game.death.DeathMessageLabel
import top.ourisland.creepersiarena.api.game.death.DeathResult
import top.ourisland.creepersiarena.api.game.mode.GameModeId
import top.ourisland.creepersiarena.core.database.JdbcDatabaseService
import top.ourisland.creepersiarena.core.identity.CiaKeySql
import java.sql.Connection
import java.util.*

internal data class DeathRecord(
    val mode: GameModeId?,
    val victim: UUID,
    val killer: UUID?,
    val cause: DeathCauseId,
    val label: DeathMessageLabel,
    val world: String?,
    val x: Double,
    val y: Double,
    val z: Double,
    val occurredAt: Long,
)

class PersistentStatsRepository(private val database: JdbcDatabaseService) {

    private val logger = LoggerFactory.getLogger(javaClass)

    fun recordDeath(match: GameSession?, result: DeathResult) {
        val location = result.victim().location
        record(
            DeathRecord(
                match?.mode(),
                result.victim().uniqueId,
                result.killer()?.uniqueId,
                result.causeId(),
                result.label(),
                location.world?.name,
                location.x,
                location.y,
                location.z,
                System.currentTimeMillis(),
            )
        )
    }

    internal fun record(death: DeathRecord) =
        database
                .transaction { connection ->
                    connection.insertDeath(death)
                    death.mode?.let { mode ->
                        connection.incrementTotals(mode, death.victim, kill = false)
                        death.killer?.let {
                            connection.incrementTotals(mode, it, kill = true)
                        }
                    }
                    Unit
                }
                .whenComplete { _, failure ->
                    if (failure != null) {
                        logger.warn("[Death] Failed to record death for {}", death.victim, failure)
                    }
                }

    private fun Connection.insertDeath(death: DeathRecord) {
        val table = database.names().matchDeaths()
        val sql =
            """
            INSERT INTO $table (
                death_id,
                match_id,
                victim_uuid,
                killer_uuid,
                cause_namespace,
                cause_path,
                label,
                world_name,
                x, y, z,
                occurred_at
            )
            VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
            """.trimIndent()
        prepareStatement(sql).use {
            it.setString(1, UUID.randomUUID().toString())
            it.setString(2, null)
            it.setString(3, death.victim.toString())
            it.setString(4, death.killer?.toString())
            CiaKeySql.bind(it, 5, 6, death.cause.key())
            it.setString(7, death.label.name)
            it.setString(8, death.world)
            it.setDouble(9, death.x)
            it.setDouble(10, death.y)
            it.setDouble(11, death.z)
            it.setLong(12, death.occurredAt)
            it.executeUpdate()
        }
    }

    private fun Connection.incrementTotals(mode: GameModeId, player: UUID, kill: Boolean) {
        val table = database.names().playerStatTotals()
        val now = System.currentTimeMillis()
        val key = "player_uuid = ? AND mode_namespace = ? AND mode_path = ?"
        val exists = prepareStatement("SELECT player_uuid FROM $table WHERE $key").use {
            it.setString(1, player.toString())
            CiaKeySql.bind(it, 2, 3, mode.key())
            it.executeQuery().use { rows -> rows.next() }
        }
        if (!exists) {
            val insert =
                """
                INSERT INTO $table (
                    player_uuid,
                    mode_namespace,
                    mode_path,
                    games_played,
                    wins,
                    losses,
                    kills,
                    deaths,
                    kill_score,
                    updated_at
                )
                VALUES (?, ?, ?, 0, 0, 0, 0, 0, 0, ?)
                """.trimIndent()
            prepareStatement(insert).use {
                it.setString(1, player.toString())
                CiaKeySql.bind(it, 2, 3, mode.key())
                it.setLong(4, now)
                it.executeUpdate()
            }
        }
        val update =
            """
            UPDATE $table
            SET
                kills = kills + ?,
                deaths = deaths + ?,
                kill_score = kill_score + ?,
                updated_at = ?
            WHERE $key
            """.trimIndent()
        prepareStatement(update).use {
            it.setLong(1, if (kill) 1 else 0)
            it.setLong(2, if (kill) 0 else 1)
            it.setLong(3, if (kill) 1 else 0)
            it.setLong(4, now)
            it.setString(5, player.toString())
            CiaKeySql.bind(it, 6, 7, mode.key())
            it.executeUpdate()
        }
    }

}
