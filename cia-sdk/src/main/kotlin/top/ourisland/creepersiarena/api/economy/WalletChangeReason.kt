package top.ourisland.creepersiarena.api.economy

@ConsistentCopyVisibility
data class WalletChangeReason private constructor(val id: WalletReasonId, val detail: String) {

    companion object {

        @JvmField
        val COMMAND: WalletReasonId = WalletReasonId.parse("core:command")

        @JvmField
        val PURCHASE: WalletReasonId = WalletReasonId.parse("core:purchase")

        @JvmField
        val UNKNOWN: WalletReasonId = WalletReasonId.parse("core:unknown")

        @JvmStatic
        @JvmName("create")
        operator fun invoke(id: WalletReasonId, detail: String?): WalletChangeReason =
            WalletChangeReason(id, detail.orEmpty())

        @JvmStatic
        fun command(detail: String?): WalletChangeReason =
            invoke(COMMAND, detail)

        @JvmStatic
        fun purchase(detail: String?): WalletChangeReason =
            invoke(PURCHASE, detail)

        @JvmStatic
        fun reward(id: WalletReasonId, detail: String?): WalletChangeReason =
            invoke(id, detail)

    }

}
