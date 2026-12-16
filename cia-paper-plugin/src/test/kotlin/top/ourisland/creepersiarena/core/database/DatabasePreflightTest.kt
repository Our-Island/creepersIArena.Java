package top.ourisland.creepersiarena.core.database

import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.io.TempDir
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.EnumSource
import org.slf4j.LoggerFactory
import top.ourisland.creepersiarena.api.database.DatabaseType
import top.ourisland.creepersiarena.core.config.model.GlobalConfig
import top.ourisland.creepersiarena.core.identity.NamespaceRegistry
import java.nio.file.Path

class DatabasePreflightTest {

    @TempDir
    lateinit var dir: Path

    @ParameterizedTest
    @EnumSource(DatabaseType::class, names = ["H2", "SQLITE"])
    fun partialSchemaAndUnsupportedVersionsBlockWrites(type: DatabaseType) {
        val settings = GlobalConfig.Database.defaults().copy(
            type = type,
            file = dir.resolve("preflight").toString(),
        )
        val logger = LoggerFactory.getLogger(javaClass)
        val database = JdbcDatabaseService(null, logger, settings)
        val owner = NamespaceRegistry().coreOwner()
        val migrations = DatabaseMigrationRegistry()
        migrations.registerMigration(owner, CoreSchemaMigration())
        migrations.registerMigration(owner, CorePreferenceSchemaMigration())
        val runner = DatabaseMigrationRunner(database, migrations, settings, logger)
        try {
            database.connection().use { connection ->
                connection.createStatement().use { sql ->
                    sql.executeUpdate("CREATE TABLE cia_players (legacy INTEGER)")
                    sql.executeUpdate("INSERT INTO cia_players VALUES (42)")
                    assertThrows(IllegalStateException::class.java, runner::runAll)
                    assertFalse(database.ready())
                    sql.executeQuery("SELECT legacy FROM cia_players").use {
                        assertTrue(it.next())
                        assertEquals(42, it.getInt(1))
                    }
                    sql.executeUpdate("DROP TABLE cia_players")
                    sql.executeUpdate("CREATE TABLE cia_schema_migrations (legacy INTEGER)")
                    sql.executeUpdate("DROP TABLE cia_schema_migrations")
                    runner.runAll()
                    assertTrue(database.ready())

                    sql.executeUpdate("UPDATE cia_schema_migrations SET version=3 WHERE version=2")
                    assertThrows(IllegalStateException::class.java, runner::runAll)
                    assertFalse(database.ready())
                    sql.executeUpdate("UPDATE cia_schema_migrations SET version=2 WHERE version=3")
                    sql.executeUpdate("UPDATE cia_schema_migrations SET checksum='invalid'")
                    assertThrows(IllegalStateException::class.java, runner::runAll)
                    assertFalse(database.ready())
                    val unchecked = settings.copy(validateMigrationChecksum = false)
                    DatabaseMigrationRunner(database, migrations, unchecked, logger).runAll()
                    assertTrue(database.ready())
                }
            }
        } finally {
            database.shutdown()
        }
    }

}
