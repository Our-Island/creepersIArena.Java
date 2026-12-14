package top.ourisland.creepersiarena.api.economy.store

import top.ourisland.creepersiarena.api.identity.CiaResourceId
import top.ourisland.creepersiarena.game.api.ContentId
import top.ourisland.creepersiarena.game.api.Namespace

@JvmRecord
data class StoreItemId(override val key: ContentId) : CiaResourceId {

    override fun toString(): String =
        asString()

    companion object {

        @JvmStatic
        fun parse(raw: String): StoreItemId =
            StoreItemId(ContentId.parse(raw))

        @JvmStatic
        fun of(key: ContentId): StoreItemId =
            StoreItemId(key)

        @JvmStatic
        fun of(namespace: Namespace, path: String): StoreItemId =
            StoreItemId(ContentId(namespace, path))

    }

}
