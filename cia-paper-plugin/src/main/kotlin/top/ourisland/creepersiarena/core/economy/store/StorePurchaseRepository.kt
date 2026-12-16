package top.ourisland.creepersiarena.core.economy.store

import org.slf4j.Logger
import top.ourisland.creepersiarena.api.economy.cosmetic.CosmeticId
import top.ourisland.creepersiarena.api.economy.store.StoreId
import top.ourisland.creepersiarena.api.economy.store.StoreItemId
import top.ourisland.creepersiarena.core.database.CiaKeySql
import top.ourisland.creepersiarena.core.database.JdbcDatabaseService
import java.sql.Connection
import java.time.Instant
import java.util.*

class StorePurchaseRepository(
    private val database: JdbcDatabaseService,
    private val logger: Logger,
) {

    fun recordPurchaseAsync(
        playerId: UUID?,
        storeId: StoreId?,
        itemId: StoreItemId?,
        transactionId: String?,
        result: String?,
    ) {
        database.write {
            recordPurchase(
                it,
                playerId,
                storeId,
                itemId,
                transactionId,
                result
            )
        }.exceptionally {
            logger.warn(
                "[Store] Failed to record purchase for {}: {}",
                playerId,
                itemId,
                it,
            )
        }
    }

    fun recordPurchase(
        connection: Connection?,
        playerId: UUID?,
        storeId: StoreId?,
        itemId: StoreItemId?,
        transactionId: String?,
        result: String?,
    ) {
        if (connection == null || playerId == null || storeId == null || itemId == null) {
            return
        }
        val table = database.names.storePurchases
        val insert = """
            INSERT INTO $table (purchase_id, player_uuid, store_namespace, store_path,
                item_namespace, item_path, transaction_id, purchased_at, result)
            VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)
        """.trimIndent()
        connection.prepareStatement(insert).use { st ->
            st.setString(1, UUID.randomUUID().toString())
            st.setString(2, playerId.toString())
            CiaKeySql.bind(st, 3, 4, storeId.key)
            CiaKeySql.bind(st, 5, 6, itemId.key)
            st.setString(7, transactionId)
            st.setLong(8, Instant.now().toEpochMilli())
            st.setString(9, result.orEmpty().trim().ifEmpty { "SUCCESS" })
            st.executeUpdate()
        }
    }

    fun recordPurchase(
        playerId: UUID?,
        storeId: StoreId?,
        itemId: StoreItemId?,
        transactionId: String?,
        result: String?,
    ) {
        database.connection().use { connection ->
            recordPurchase(connection, playerId, storeId, itemId, transactionId, result)
        }
    }

    fun grantCosmeticEntitlement(
        connection: Connection?,
        playerId: UUID?,
        storeId: StoreId?,
        itemId: StoreItemId?,
        cosmeticId: CosmeticId?,
        source: String?,
    ) {
        if (connection == null || playerId == null || cosmeticId == null) {
            return
        }
        val table = database.names.storeEntitlements
        connection.prepareStatement(
            "DELETE FROM $table WHERE player_uuid = ? " +
                    "AND entitlement_namespace = ? AND entitlement_path = ?",
        ).use {
            it.setString(1, playerId.toString())
            CiaKeySql.bind(it, 2, 3, cosmeticId.key)
            it.executeUpdate()
        }
        val insert = """
            INSERT INTO $table (player_uuid, entitlement_namespace, entitlement_path,
                store_namespace, store_path, item_namespace, item_path, granted_at, grant_source)
            VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)
        """.trimIndent()
        connection.prepareStatement(insert).use { st ->
            st.setString(1, playerId.toString())
            CiaKeySql.bind(st, 2, 3, cosmeticId.key)
            CiaKeySql.bindNullable(st, 4, 5, storeId?.key)
            CiaKeySql.bindNullable(st, 6, 7, itemId?.key)
            st.setLong(8, Instant.now().toEpochMilli())
            st.setString(9, source.orEmpty().trim().ifEmpty { "store" })
            st.executeUpdate()
        }
    }

}
