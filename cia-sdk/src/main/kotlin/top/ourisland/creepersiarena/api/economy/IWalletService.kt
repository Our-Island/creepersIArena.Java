package top.ourisland.creepersiarena.api.economy

import java.util.*

interface IWalletService {

    fun loaded(playerId: UUID?): Boolean

    fun balance(playerId: UUID?, currencyId: CurrencyId?): Long

    fun balances(playerId: UUID?): Map<CurrencyId, Long>

    fun deposit(
        playerId: UUID?,
        amount: CurrencyAmount?,
        reason: WalletChangeReason?
    ): WalletTransactionResult

    fun withdraw(
        playerId: UUID?,
        cost: CurrencyCost?,
        reason: WalletChangeReason?
    ): WalletTransactionResult

    fun set(
        playerId: UUID?,
        amount: CurrencyAmount?,
        reason: WalletChangeReason?
    ): WalletTransactionResult

    fun canAfford(
        playerId: UUID?,
        cost: CurrencyCost?
    ): Boolean

}
