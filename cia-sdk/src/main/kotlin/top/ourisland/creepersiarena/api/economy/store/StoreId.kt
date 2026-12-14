package top.ourisland.creepersiarena.api.economy.store

import top.ourisland.creepersiarena.api.identity.CiaResourceId
import top.ourisland.creepersiarena.game.api.ContentId
import top.ourisland.creepersiarena.game.api.Namespace

@JvmRecord
data class StoreId(override val key: ContentId) : CiaResourceId {

    override fun toString(): String =
        asString()

    companion object {

        @JvmStatic
        fun parse(raw: String): StoreId =
            StoreId(ContentId.parse(raw))

        @JvmStatic
        fun of(key: ContentId): StoreId =
            StoreId(key)

        @JvmStatic
        fun of(namespace: Namespace, path: String): StoreId =
            StoreId(ContentId(namespace, path))

    }

}
