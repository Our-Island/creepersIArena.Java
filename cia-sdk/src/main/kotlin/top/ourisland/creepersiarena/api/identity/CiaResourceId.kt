package top.ourisland.creepersiarena.api.identity

import top.ourisland.creepersiarena.game.api.ContentId
import top.ourisland.creepersiarena.game.api.Namespace

interface CiaResourceId {

    @Suppress("INAPPLICABLE_JVM_NAME")
    @get:JvmName("key")
    val key: ContentId

    fun namespace(): Namespace =
        key.namespace

    fun path(): String =
        key.path

    fun asString(): String =
        key.asString()

}
