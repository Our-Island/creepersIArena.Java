package top.ourisland.creepersiarena.api.economy

import top.ourisland.creepersiarena.api.identity.CiaResourceId
import top.ourisland.creepersiarena.game.api.ContentId
import top.ourisland.creepersiarena.game.api.Namespace

@JvmRecord
data class CurrencyId(override val key: ContentId) : CiaResourceId {

    override fun toString(): String =
        asString()

    companion object {

        @JvmStatic
        fun parse(raw: String): CurrencyId =
            CurrencyId(ContentId.parse(raw))

        @JvmStatic
        fun of(key: ContentId): CurrencyId =
            CurrencyId(key)

        @JvmStatic
        fun of(namespace: Namespace, path: String): CurrencyId =
            CurrencyId(ContentId(namespace, path))

    }

}
