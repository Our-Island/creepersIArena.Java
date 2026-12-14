package top.ourisland.creepersiarena.api.identity

import top.ourisland.creepersiarena.extension.api.ExtensionId
import top.ourisland.creepersiarena.game.api.Namespace

/** Runtime-issued capability. Registries compare owners by identity, even across reloads. */
interface RegistrationOwner {

    fun extensionId(): ExtensionId

    fun namespace(): Namespace

    fun sameAuthority(other: RegistrationOwner?): Boolean =
        this === other

}
