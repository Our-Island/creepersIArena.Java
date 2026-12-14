package top.ourisland.creepersiarena.api.database

import top.ourisland.creepersiarena.api.identity.RegistrationOwner

interface IDatabaseMigrationRegistry {

    fun registerMigration(owner: RegistrationOwner, migration: IDatabaseMigration)

    fun migrations(): List<IDatabaseMigration>

}
