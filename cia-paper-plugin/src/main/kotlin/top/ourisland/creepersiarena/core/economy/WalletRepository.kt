package top.ourisland.creepersiarena.core.economy

import top.ourisland.creepersiarena.api.economy.CurrencyId
import top.ourisland.creepersiarena.api.economy.WalletChangeReason
import top.ourisland.creepersiarena.core.database.CiaKeySql
import top.ourisland.creepersiarena.core.database.JdbcDatabaseService
import java.sql.Connection
import java.time.Instant
import java.util.*

class WalletRepository(private val database: JdbcDatabaseService) {

    fun loadBalances(playerId: UUID?): Map<CurrencyId, Long> =
        database.connection().use { loadBalances(it, playerId) }

    fun loadBalances(connection: Connection, playerId: UUID?): Map<CurrencyId, Long> {
        val out = LinkedHashMap<CurrencyId, Long>()
        if (playerId == null) return out
        val table = database.names.walletBalances
        connection.prepareStatement(
            "SELECT currency_namespace, currency_path, balance FROM $table WHERE player_uuid = ?",
        ).use {
            it.setString(1, playerId.toString())
            it.executeQuery().use { rs ->
                while (rs.next()) {
                    val currency = CurrencyId.of(CiaKeySql.read(rs, 1, 2))
                    out[currency] = rs.getLong(3).coerceAtLeast(0L)
                }
            }
        }
        return out
    }

    fun saveBalance(
        playerId: UUID?,
        currencyId: CurrencyId?,
        balance: Long
    ) =
        database.connection().use {
            saveBalance(it, playerId, currencyId, balance)
        }

    fun saveBalance(
        connection: Connection?,
        playerId: UUID?,
        currencyId: CurrencyId?,
        balance: Long,
    ) {
        if (connection == null || playerId == null || currencyId == null) return
        val table = database.names.walletBalances
        val now = Instant.now().toEpochMilli()
        connection.prepareStatement(
            "DELETE FROM $table WHERE player_uuid = ? AND currency_namespace = ? AND " +
                    "currency_path = ?",
        ).use {
            it.setString(1, playerId.toString())
            CiaKeySql.bind(it, 2, 3, currencyId.key)
            it.executeUpdate()
        }
        connection.prepareStatement(
            "INSERT INTO $table (player_uuid, currency_namespace, currency_path, balance, " +
                    "updated_at) VALUES (?, ?, ?, ?, ?)",
        ).use {
            it.setString(1, playerId.toString())
            CiaKeySql.bind(it, 2, 3, currencyId.key)
            it.setLong(4, balance.coerceAtLeast(0L))
            it.setLong(5, now)
            it.executeUpdate()
        }
    }

    fun saveBalances(
        connection: Connection?,
        playerId: UUID?,
        balances: Map<out CurrencyId?, Long?>?,
    ) {
        if (connection == null || playerId == null || balances.isNullOrEmpty()) return
        val table = database.names.walletBalances
        val now = Instant.now().toEpochMilli()
        val player = playerId.toString()
        connection.prepareStatement(
            "DELETE FROM $table WHERE player_uuid = ? AND currency_namespace = ? AND " +
                    "currency_path = ?",
        ).use { delete ->
            connection.prepareStatement(
                "INSERT INTO $table (player_uuid, currency_namespace, currency_path, balance, " +
                        "updated_at) VALUES (?, ?, ?, ?, ?)",
            ).use { insert ->
                for ((currencyId, value) in balances) {
                    if (currencyId == null) continue
                    val balance = value ?: 0L
                    delete.setString(1, player)
                    CiaKeySql.bind(delete, 2, 3, currencyId.key)
                    delete.addBatch()
                    insert.setString(1, player)
                    CiaKeySql.bind(insert, 2, 3, currencyId.key)
                    insert.setLong(4, balance.coerceAtLeast(0L))
                    insert.setLong(5, now)
                    insert.addBatch()
                }
                delete.executeBatch()
                insert.executeBatch()
            }
        }
    }

    fun appendTransaction(
        playerId: UUID?,
        currencyId: CurrencyId?,
        deltaAmount: Long,
        balanceBefore: Long,
        balanceAfter: Long,
        reason: WalletChangeReason?,
    ): String? {
        database.connection().use { connection ->
            return appendTransaction(
                connection,
                playerId,
                currencyId,
                deltaAmount,
                balanceBefore,
                balanceAfter,
                reason,
            )
        }
    }

    fun appendTransaction(
        connection: Connection?,
        playerId: UUID?,
        currencyId: CurrencyId?,
        deltaAmount: Long,
        balanceBefore: Long,
        balanceAfter: Long,
        reason: WalletChangeReason?,
    ): String? {
        if (connection == null || playerId == null || currencyId == null || deltaAmount == 0L) return null
        val transactionId = UUID.randomUUID().toString()
        insertTransactionHeader(connection, transactionId, playerId, reason, true)
        insertTransactionEntry(
            connection,
            transactionId,
            currencyId,
            deltaAmount,
            balanceBefore,
            balanceAfter,
        )
        return transactionId
    }

    private fun insertTransactionHeader(
        connection: Connection,
        transactionId: String,
        playerId: UUID,
        reason: WalletChangeReason?,
        success: Boolean,
    ) {
        val actualReason = reason ?: WalletChangeReason(WalletChangeReason.UNKNOWN, "")
        val table = database.names.walletTransactions
        connection.prepareStatement(
            "INSERT INTO $table (transaction_id, player_uuid, actor_uuid, reason_namespace, " +
                    "reason_path, reason_detail, success, created_at) VALUES (?, ?, ?, ?, ?, " +
                    "?, ?, ?)",
        ).use {
            it.setString(1, transactionId)
            it.setString(2, playerId.toString())
            it.setString(3, null)
            CiaKeySql.bind(it, 4, 5, actualReason.id().key)
            it.setString(6, actualReason.detail())
            it.setBoolean(7, success)
            it.setLong(8, Instant.now().toEpochMilli())
            it.executeUpdate()
        }
    }

    private fun insertTransactionEntry(
        connection: Connection,
        transactionId: String,
        currencyId: CurrencyId,
        deltaAmount: Long,
        balanceBefore: Long,
        balanceAfter: Long,
    ) {
        val table = database.names.walletTransactionEntries
        connection.prepareStatement(
            "INSERT INTO $table (transaction_id, currency_namespace, currency_path, " +
                    "delta_amount, balance_before, balance_after) VALUES (?, ?, ?, ?, ?, ?)",
        ).use {
            it.setString(1, transactionId)
            CiaKeySql.bind(it, 2, 3, currencyId.key)
            it.setLong(4, deltaAmount)
            it.setLong(5, balanceBefore.coerceAtLeast(0L))
            it.setLong(6, balanceAfter.coerceAtLeast(0L))
            it.executeUpdate()
        }
    }

}
