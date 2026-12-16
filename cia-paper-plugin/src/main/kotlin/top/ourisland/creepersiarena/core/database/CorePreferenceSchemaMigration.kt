package top.ourisland.creepersiarena.core.database

import top.ourisland.creepersiarena.api.database.DatabaseType
import top.ourisland.creepersiarena.api.database.IDatabaseMigration
import top.ourisland.creepersiarena.extension.api.ExtensionId
import java.sql.Connection

class CorePreferenceSchemaMigration : IDatabaseMigration {

    override fun ownerId(): ExtensionId =
        ExtensionId("core")

    override fun version(): Int =
        2

    override fun name(): String =
        "player_preferences"

    override fun checksum(): String =
        "core-player-preferences-v2-2026-07-01"

    override fun apply(
        connection: Connection,
        type: DatabaseType,
        tablePrefix: String,
    ) {
        val names = DatabaseNames(tablePrefix)
        connection.createStatement().use {
            it.executeUpdate(
                "CREATE TABLE ${names.playerPreferences} (player_uuid VARCHAR(36) NOT NULL " +
                        "PRIMARY KEY, particles_enabled BOOLEAN NOT NULL, " +
                        "scoreboard_enabled BOOLEAN NOT NULL, updated_at BIGINT NOT NULL)",
            )
        }
    }

}
