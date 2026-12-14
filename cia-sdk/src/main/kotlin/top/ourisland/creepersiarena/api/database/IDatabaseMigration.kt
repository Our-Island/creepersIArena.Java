package top.ourisland.creepersiarena.api.database

import top.ourisland.creepersiarena.extension.api.ExtensionId
import java.sql.Connection

interface IDatabaseMigration {

    fun ownerId(): ExtensionId

    fun version(): Int

    fun name(): String

    fun checksum(): String

    @Throws(Exception::class)
    fun apply(
        connection: Connection,
        type: DatabaseType,
        tablePrefix: String
    )

}
