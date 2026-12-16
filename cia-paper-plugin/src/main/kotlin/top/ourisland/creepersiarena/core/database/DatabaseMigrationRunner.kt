package top.ourisland.creepersiarena.core.database

import org.slf4j.Logger
import top.ourisland.creepersiarena.api.database.DatabaseType
import top.ourisland.creepersiarena.api.database.IDatabaseMigration
import top.ourisland.creepersiarena.core.config.model.GlobalConfig
import java.sql.Connection
import java.sql.SQLException

class DatabaseMigrationRunner(
    private val database: JdbcDatabaseService,
    private val registry: DatabaseMigrationRegistry,
    private val config: GlobalConfig.Database,
    private val logger: Logger,
) {

    private data class Version(
        val owner: String,
        val number: Int
    )

    private val IDatabaseMigration.key
        get() = Version(ownerId().value, version())
    private val names = database.names
    private val history = sqlIdentifier(names.schemaMigrations)

    fun runAll() {
        database.ready(false)
        val migrations = registry.migrations()
        database.runMigration {
            database.connection().use {
                val applied = it.preflight(migrations)
                it.ensureHistory()
                migrations.forEach { migration ->
                    if (migration.key !in applied)
                        it.applyMigration(migration)
                }
            }
        }
        database.ready(true)
        logger.info(
            "[Database] Migrations complete: type={} prefix={} count={}",
            database.type(),
            database.tablePrefix(),
            migrations.size,
        )
    }

    private fun Connection.preflight(migrations: List<IDatabaseMigration>): Set<Version> {
        check(isValid(5)) { "Database connection failed validation" }
        val metadata = metaData
        val namespace = when (database.type()) {
            DatabaseType.SQLITE, DatabaseType.MYSQL -> null
            else -> schema
        }
        val tables = metadata.getTables(
            catalog,
            namespace,
            "%",
            null
        ).use { rows ->
            buildSet {
                while (rows.next())
                    add(rows.getString("TABLE_NAME").lowercase())
            }
        }
        val applied = if (history.lowercase() in tables) readHistory() else emptyMap()
        val known = migrations.associateBy { it.key }
        for ((key, checksum) in applied) {
            val migration = known[key]
            if (migration == null) {
                check(key.owner != "core") { "Unsupported core schema version ${key.number}" }
                continue
            }
            check(!config.validateMigrationChecksum || migration.checksum() == checksum) {
                "Migration checksum mismatch for ${key.owner}:${key.number}"
            }
        }
        for (group in migrations.groupBy { it.ownerId() }.values) {
            val pending = group.dropWhile { it.key in applied }
            check(pending.none { it.key in applied }) {
                "Incomplete migration history for ${group.first().ownerId().value}"
            }
        }
        val initial = listOf(
            names.players,
            names.walletBalances,
            names.walletTransactions,
            names.walletTransactionEntries,
            names.cosmeticUnlocks,
            names.cosmeticSelections,
            names.storePurchases,
            names.storeEntitlements,
            names.matches,
            names.matchPlayers,
            names.matchDeaths,
            names.playerStatTotals,
        )
        migrations.forEach { migration ->
            val expected = when (migration) {
                is CoreSchemaMigration -> initial
                is CorePreferenceSchemaMigration -> listOf(names.playerPreferences)
                else -> return@forEach
            }
            expected.forEach { table ->
                val exists = table.lowercase() in tables
                check(exists == (migration.key in applied)) {
                    "Schema history disagrees with table $table. Verify the backup before startup."
                }
            }
        }
        return applied.keys
    }

    private fun Connection.readHistory(): Map<Version, String> {
        val sql = "SELECT owner_id, version, checksum FROM $history"
        return createStatement().use { statement ->
            statement.executeQuery(sql).use { rows ->
                buildMap {
                    while (rows.next()) {
                        val key = Version(rows.getString(1), rows.getInt(2))
                        check(put(key, rows.getString(3)) == null) { "Duplicate migration $key" }
                    }
                }
            }
        }
    }

    private fun Connection.ensureHistory() {
        val sql = """
            CREATE TABLE IF NOT EXISTS $history (
                owner_id VARCHAR(128) NOT NULL,
                version INTEGER NOT NULL,
                name VARCHAR(128) NOT NULL,
                checksum VARCHAR(128) NOT NULL,
                applied_at BIGINT NOT NULL,
                PRIMARY KEY (owner_id, version)
            )
        """.trimIndent()
        createStatement().use { it.executeUpdate(sql) }
    }

    private fun Connection.applyMigration(migration: IDatabaseMigration) {
        val previous = autoCommit
        autoCommit = false
        try {
            migration.apply(
                this,
                database.type(),
                database.tablePrefix()
            )
            val sql = """
                INSERT INTO $history (owner_id, version, name, checksum, applied_at)
                VALUES (?, ?, ?, ?, ?)
            """.trimIndent()
            prepareStatement(sql).use {
                it.setString(1, migration.ownerId().value)
                it.setInt(2, migration.version())
                it.setString(3, migration.name())
                it.setString(4, migration.checksum())
                it.setLong(5, System.currentTimeMillis())
                it.executeUpdate()
            }
            commit()
        } catch (failure: Throwable) {
            try {
                rollback()
            } catch (rollback: SQLException) {
                failure.addSuppressed(rollback)
            }
            throw failure
        } finally {
            autoCommit = previous
        }
        logger.info(
            "[Database] Applied migration {}:{} {}",
            migration.ownerId().value,
            migration.version(),
            migration.name(),
        )
    }

}
