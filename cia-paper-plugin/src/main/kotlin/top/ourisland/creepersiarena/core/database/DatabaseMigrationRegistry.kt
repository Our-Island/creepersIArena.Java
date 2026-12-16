package top.ourisland.creepersiarena.core.database

import top.ourisland.creepersiarena.api.database.IDatabaseMigration
import top.ourisland.creepersiarena.api.database.IDatabaseMigrationRegistry
import top.ourisland.creepersiarena.api.identity.RegistrationOwner
import java.util.concurrent.CopyOnWriteArrayList

class DatabaseMigrationRegistry : IDatabaseMigrationRegistry {

    private val migrations = CopyOnWriteArrayList<IDatabaseMigration>()

    @Synchronized
    override fun registerMigration(owner: RegistrationOwner, migration: IDatabaseMigration) {
        require(owner.extensionId() == migration.ownerId()) {
            "Migration owner mismatch: expected ${owner.extensionId()} but got ${migration.ownerId()}"
        }
        require(migrations.none {
            it.ownerId() == migration.ownerId() && it.version() == migration.version()
        }) {
            "Duplicate migration ${migration.ownerId().value}:${migration.version()}"
        }
        migrations += migration
    }

    override fun migrations(): List<IDatabaseMigration> =
        java.util.List.copyOf(
            migrations.sortedWith(
                compareBy(
                    { it.ownerId().value },
                    { it.version() })
            )
        )

    fun clearOwner(owner: RegistrationOwner) {
        migrations.removeIf { it.ownerId() == owner.extensionId() }
    }

}
