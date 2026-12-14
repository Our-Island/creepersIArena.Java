package top.ourisland.creepersiarena.api.identity

import top.ourisland.creepersiarena.game.api.ContentId

/** Each context issues keys in its own scope, even when two contexts share an owner. */
class ExtensionContextAttributes(@get:JvmName("owner") val owner: RegistrationOwner) {

    fun <T> key(path: String, type: Class<T>): ContextAttributeKey<T> =
        ContextAttributeKey(
            this,
            ContentId(owner.namespace(), path),
            type
        )

}
