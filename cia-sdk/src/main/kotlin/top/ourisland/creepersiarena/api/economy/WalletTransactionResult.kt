package top.ourisland.creepersiarena.api.economy

@ConsistentCopyVisibility
data class WalletTransactionResult private constructor(
    val success: Boolean,
    val disabled: Boolean,
    val beforeBalances: Map<CurrencyId, Long>,
    val afterBalances: Map<CurrencyId, Long>,
    val missingAmounts: Map<CurrencyId, Long>,
    val reason: WalletChangeReason?
) {

    companion object {

        @JvmStatic
        @JvmName("create")
        operator fun invoke(
            success: Boolean,
            disabled: Boolean,
            beforeBalances: Map<CurrencyId, Long>?,
            afterBalances: Map<CurrencyId, Long>?,
            missingAmounts: Map<CurrencyId, Long>?,
            reason: WalletChangeReason?
        ): WalletTransactionResult =
            WalletTransactionResult(
                success,
                disabled,
                java.util.Map.copyOf(beforeBalances.orEmpty()),
                java.util.Map.copyOf(afterBalances.orEmpty()),
                java.util.Map.copyOf(missingAmounts.orEmpty()),
                reason
            )

        @JvmStatic
        fun disabled(reason: WalletChangeReason?): WalletTransactionResult =
            invoke(
                success = false,
                disabled = true,
                beforeBalances = null,
                afterBalances = null,
                missingAmounts = null,
                reason = reason
            )

    }

}
