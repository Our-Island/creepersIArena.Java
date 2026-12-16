package top.ourisland.creepersiarena.core.economy.cosmetic

import top.ourisland.creepersiarena.api.economy.cosmetic.CosmeticId
import top.ourisland.creepersiarena.api.economy.cosmetic.CosmeticSlot
import top.ourisland.creepersiarena.core.database.CiaKeySql
import top.ourisland.creepersiarena.core.database.JdbcDatabaseService
import java.sql.Connection
import java.time.Instant
import java.util.*

class CosmeticRepository(private val database: JdbcDatabaseService) {

    fun loadUnlocks(playerId: UUID?): Set<CosmeticId> {
        val out = LinkedHashSet<CosmeticId>()
        if (playerId == null) return out
        val table = database.names.cosmeticUnlocks
        database.connection().use { connection ->
            connection.prepareStatement(
                "SELECT cosmetic_namespace, cosmetic_path FROM $table WHERE player_uuid = ?",
            ).use {
                it.setString(1, playerId.toString())
                it.executeQuery().use {
                    while (it.next())
                        out.add(CosmeticId.of(CiaKeySql.read(it, 1, 2)))
                }
            }
        }
        return out
    }

    fun loadSelections(playerId: UUID?): Map<CosmeticSlot, CosmeticId> {
        val out = EnumMap<CosmeticSlot, CosmeticId>(CosmeticSlot::class.java)
        if (playerId == null) return out
        val table = database.names.cosmeticSelections
        database.connection().use { connection ->
            connection.prepareStatement(
                "SELECT slot, cosmetic_namespace, cosmetic_path FROM $table WHERE player_uuid = ?",
            ).use {
                it.setString(1, playerId.toString())
                it.executeQuery().use { rs ->
                    while (rs.next()) {
                        try {
                            val slot = CosmeticSlot.valueOf(rs.getString(1))
                            out[slot] = CosmeticId.of(CiaKeySql.read(rs, 2, 3))
                        } catch (_: IllegalArgumentException) {
                            continue
                        }
                    }
                }
            }
        }
        return out
    }

    fun saveUnlock(playerId: UUID?, cosmeticId: CosmeticId?) {
        database.connection().use {
            saveUnlock(it, playerId, cosmeticId)
        }
    }

    fun saveUnlock(
        connection: Connection?,
        playerId: UUID?,
        cosmeticId: CosmeticId?,
    ) {
        if (playerId == null || cosmeticId == null) return
        saveUnlocks(connection, playerId, setOf(cosmeticId))
    }

    fun saveUnlocks(
        connection: Connection?,
        playerId: UUID?,
        cosmeticIds: Collection<CosmeticId?>?,
    ) {
        if (connection == null || playerId == null || cosmeticIds.isNullOrEmpty()) return
        val table = database.names.cosmeticUnlocks
        val now = Instant.now().toEpochMilli()
        val player = playerId.toString()
        connection
                .prepareStatement(
                    "DELETE FROM $table WHERE player_uuid = ? AND cosmetic_namespace = ? AND " +
                            "cosmetic_path = ?",
                )
                .use { delete ->
                    connection.prepareStatement(
                        "INSERT INTO $table (player_uuid, cosmetic_namespace, cosmetic_path, " +
                                "unlocked_at) VALUES (?, ?, ?, ?)",
                    ).use { insert ->
                        cosmeticIds.forEach {
                            if (it == null) return@forEach
                            delete.setString(1, player)
                            CiaKeySql.bind(delete, 2, 3, it.key)
                            delete.addBatch()
                            insert.setString(1, player)
                            CiaKeySql.bind(insert, 2, 3, it.key)
                            insert.setLong(4, now)
                            insert.addBatch()
                        }
                        delete.executeBatch()
                        insert.executeBatch()
                    }
                }
    }

    fun saveSelection(
        playerId: UUID?,
        slot: CosmeticSlot?,
        cosmeticId: CosmeticId?,
    ) =
        database.connection().use {
            saveSelection(it, playerId, slot, cosmeticId)
        }

    fun saveSelection(
        connection: Connection?,
        playerId: UUID?,
        slot: CosmeticSlot?,
        cosmeticId: CosmeticId?,
    ) {
        if (playerId == null || slot == null) return
        val selections = EnumMap<CosmeticSlot, CosmeticId>(CosmeticSlot::class.java)
        selections[slot] = cosmeticId
        saveSelections(connection, playerId, selections)
    }

    fun saveSelections(
        connection: Connection?,
        playerId: UUID?,
        selections: Map<out CosmeticSlot?, CosmeticId?>?,
    ) {
        if (connection == null || playerId == null || selections.isNullOrEmpty()) return
        val table = database.names.cosmeticSelections
        val now = Instant.now().toEpochMilli()
        val player = playerId.toString()
        connection
                .prepareStatement(
                    "DELETE FROM $table WHERE player_uuid = ? AND slot = ?",
                )
                .use { delete ->
                    connection.prepareStatement(
                        "INSERT INTO $table (player_uuid, slot, cosmetic_namespace, cosmetic_path, " +
                                "selected_at) VALUES (?, ?, ?, ?, ?)",
                    ).use { insert ->
                        for ((slot, cosmeticId) in selections) {
                            if (slot == null) continue
                            delete.setString(1, player)
                            delete.setString(2, slot.name)
                            delete.addBatch()
                            if (cosmeticId == null) continue
                            insert.setString(1, player)
                            insert.setString(2, slot.name)
                            CiaKeySql.bind(insert, 3, 4, cosmeticId.key)
                            insert.setLong(5, now)
                            insert.addBatch()
                        }
                        delete.executeBatch()
                        insert.executeBatch()
                    }
                }
    }

}
