package top.ourisland.creepersiarena.api.economy.cosmetic

import top.ourisland.creepersiarena.api.identity.CiaResourceId
import top.ourisland.creepersiarena.game.api.ContentId
import top.ourisland.creepersiarena.game.api.Namespace

@JvmRecord
data class CosmeticId(override val key: ContentId) : CiaResourceId {

    override fun toString(): String =
        asString()

    companion object {

        @JvmStatic
        fun parse(raw: String): CosmeticId =
            CosmeticId(ContentId.parse(raw))

        @JvmStatic
        fun of(key: ContentId): CosmeticId =
            CosmeticId(key)

        @JvmStatic
        fun of(namespace: Namespace, path: String): CosmeticId =
            CosmeticId(ContentId(namespace, path))

    }

}
