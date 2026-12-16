package top.ourisland.creepersiarena.api.economy

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class CostAndBalanceTest {

    private val coin = CurrencyId.parse("example:coin")

    @Test
    fun costSnapshotsItsInputAndOnlyTheFactoryFiltersNonPositiveAmounts() {
        val charge = CurrencyAmount(coin, 4)
        val refund = CurrencyAmount(coin, -2)
        val items = mutableListOf(charge, refund)
        val cost = CurrencyCost(items)
        items.clear()

        assertEquals(listOf(charge, refund), cost.amounts)
        assertEquals(
            CurrencyCost(listOf(charge)),
            CurrencyCost.of(charge, null, refund)
        )
        assertEquals(CurrencyCost.free(), CurrencyCost(null))
    }

    @Test
    fun receiptsKeepIndependentSnapshotsAndNormalizeAbsentFields() {
        val reason = WalletChangeReason.command(null)
        val balances = mutableMapOf(coin to 5L)
        val receipt = WalletTransactionResult(
            true,
            false,
            balances,
            balances,
            null,
            reason
        )
        balances.clear()

        assertEquals(reason, WalletChangeReason(WalletChangeReason.COMMAND, ""))
        assertEquals(mapOf(coin to 5L), receipt.beforeBalances)
        assertEquals(mapOf(coin to 5L), receipt.afterBalances)
        assertTrue(receipt.missingAmounts.isEmpty())
        assertEquals(
            WalletTransactionResult.disabled(reason),
            WalletTransactionResult(
                false,
                true,
                null,
                null,
                null,
                reason
            ),
        )
    }

}
