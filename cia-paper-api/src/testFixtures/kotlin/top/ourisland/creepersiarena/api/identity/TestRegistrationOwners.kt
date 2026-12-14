package top.ourisland.creepersiarena.api.identity

import top.ourisland.creepersiarena.extension.api.ExtensionId
import top.ourisland.creepersiarena.game.api.Namespace

object TestRegistrationOwners {

    @JvmStatic
    fun issue(extensionId: String, namespace: String): RegistrationOwner =
        Owner(ExtensionId(extensionId), Namespace(namespace))

    private data class Owner(
        val id: ExtensionId,
        val namespace: Namespace
    ) : RegistrationOwner {

        override fun extensionId() =
            id

        override fun namespace() =
            namespace

        override fun toString() =
            "${id.value}[${namespace.value}]"

    }

}
