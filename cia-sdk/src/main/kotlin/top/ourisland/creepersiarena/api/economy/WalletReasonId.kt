package top.ourisland.creepersiarena.api.economy

import top.ourisland.creepersiarena.api.identity.CiaResourceId
import top.ourisland.creepersiarena.game.api.ContentId
import top.ourisland.creepersiarena.game.api.Namespace

@JvmRecord
data class WalletReasonId(override val key: ContentId) : CiaResourceId {

    override fun toString(): String =
        asString()

    companion object {

        @JvmStatic
        fun parse(raw: String): WalletReasonId =
            WalletReasonId(ContentId.parse(raw))

        @JvmStatic
        fun of(key: ContentId): WalletReasonId =
            WalletReasonId(key)

        @JvmStatic
        fun of(namespace: Namespace, path: String): WalletReasonId =
            WalletReasonId(ContentId(namespace, path))

    }

}
