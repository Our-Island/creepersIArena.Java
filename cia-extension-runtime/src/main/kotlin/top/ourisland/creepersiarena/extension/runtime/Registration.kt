package top.ourisland.creepersiarena.extension.runtime

import top.ourisland.creepersiarena.extension.api.ExtensionDefinition
import top.ourisland.creepersiarena.extension.api.ExtensionId

internal data class Violation(
    val path: String,
    val reason: String
)

internal interface OwnershipManifest : AutoCloseable {

    val owner: ExtensionId

}

internal interface RegistrationTransaction : AutoCloseable {

    val owner: ExtensionId

    fun validate(definition: ExtensionDefinition): List<Violation>

    fun commit(): OwnershipManifest

    fun rollback()

}
