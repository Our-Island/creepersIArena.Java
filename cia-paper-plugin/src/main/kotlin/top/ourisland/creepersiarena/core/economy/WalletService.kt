package top.ourisland.creepersiarena.core.economy

import org.slf4j.Logger
import top.ourisland.creepersiarena.api.ability.CoreAbilities
import top.ourisland.creepersiarena.api.ability.IAbilityGate
import top.ourisland.creepersiarena.api.economy.*
import top.ourisland.creepersiarena.core.database.JdbcDatabaseService
import top.ourisland.creepersiarena.core.player.PlayerDataParticipant
import top.ourisland.creepersiarena.core.player.PlayerDataService
import java.util.*
import java.util.concurrent.ConcurrentHashMap

class WalletService(
    private val logger: Logger,
    private val database: JdbcDatabaseService,
    private val playerData: PlayerDataService,
    private val currencies: CurrencyRegistry,
    private val abilities: IAbilityGate,
) : IWalletService, PlayerDataParticipant {

    private data class Change(
        val currency: CurrencyId,
        val delta: Long,
        val before: Long,
        val after: Long,
    )

    private val repository = WalletRepository(database)
    private val wallets = ConcurrentHashMap<UUID, Map<CurrencyId, Long>>()

    override fun load(playerId: UUID) {
        wallets[playerId] = repository.loadBalances(playerId)
    }

    override fun unload(playerId: UUID) {
        wallets.remove(playerId)
    }

    override fun flushAll() {
        database.runTransactionWork {
            for ((player, balances) in wallets) {
                repository.saveBalances(it, player, balances)
            }
        }
    }

    override fun loaded(playerId: UUID?): Boolean =
        playerId != null
                && playerData.loaded(playerId)
                && wallets.containsKey(playerId)

    override fun balance(playerId: UUID?, currencyId: CurrencyId?): Long =
        when {
            currencyId == null || !loaded(playerId) -> 0
            else -> wallets[playerId]?.get(currencyId) ?: 0
        }

    override fun balances(playerId: UUID?): Map<CurrencyId, Long> =
        when (playerId) {
            null -> linkedMapOf()
            else -> currencies.currencies().associate {
                it.id() to balance(playerId, it.id())
            }
        }

    override fun deposit(
        playerId: UUID?,
        amount: CurrencyAmount?,
        reason: WalletChangeReason?
    ): WalletTransactionResult =
        change(
            playerId,
            reason,
            amount?.positive() == true
        ) {
            requireNotNull(amount)
            val id = requireNotNull(amount.currencyId)
            val current = it[id] ?: 0L
            val requested = amount.amount
            val next =
                if (current > Long.MAX_VALUE - requested)
                    Long.MAX_VALUE
                else
                    current + requested
            listOf(
                Change(
                    id,
                    requested,
                    current,
                    next.coerceAtLeast(0)
                )
            )
        }

    override fun set(
        playerId: UUID?,
        amount: CurrencyAmount?,
        reason: WalletChangeReason?
    ): WalletTransactionResult =
        change(
            playerId,
            reason,
            amount != null
        ) {
            requireNotNull(amount)
            val id = requireNotNull(amount.currencyId)
            val current = it[id] ?: 0L
            val next = amount.amount.coerceAtLeast(0)
            listOf(
                Change(
                    id,
                    next - current,
                    current,
                    next
                )
            )
        }

    override fun withdraw(
        playerId: UUID?,
        cost: CurrencyCost?,
        reason: WalletChangeReason?
    ): WalletTransactionResult =
        change(
            playerId,
            reason,
            cost != null,
            cost
        ) { balances ->
            val remaining = balances.toMutableMap()
            requireNotNull(cost).amounts
                    .filter { it.positive() }
                    .map { amount ->
                        val id = requireNotNull(amount.currencyId)
                        val current = remaining[id] ?: 0L
                        val next = (current - amount.amount).coerceAtLeast(0)
                        remaining[id] = next
                        Change(
                            id,
                            -amount.amount,
                            current,
                            next
                        )
                    }
        }

    @Synchronized
    private fun change(
        playerId: UUID?,
        reason: WalletChangeReason?,
        valid: Boolean,
        cost: CurrencyCost? = null,
        calculate: (Map<CurrencyId, Long>) -> List<Change>,
    ): WalletTransactionResult {
        if (!abilities.isEnabledForGame(CoreAbilities.CURRENCY, "currency") ||
            playerId == null || !loaded(playerId)
        ) return WalletTransactionResult.disabled(reason)

        if (!valid) {
            return WalletTransactionResult(
                success = false,
                disabled = false,
                beforeBalances = emptyMap(),
                afterBalances = emptyMap(),
                missingAmounts = emptyMap(),
                reason = reason
            )
        }
        val before = balances(playerId)
        val missing = missing(playerId, cost)
        if (missing.isNotEmpty()) {
            return WalletTransactionResult(
                success = false,
                disabled = false,
                beforeBalances = before,
                afterBalances = before,
                missingAmounts = missing,
                reason = reason
            )
        }

        val current = wallets[playerId] ?: return WalletTransactionResult.disabled(reason)
        val changes = calculate(current)
        if (changes.isNotEmpty()) {
            val next = current + changes.associate { it.currency to it.after }
            if (!persist(playerId, changes, reason)) {
                return WalletTransactionResult(
                    success = false,
                    disabled = false,
                    beforeBalances = before,
                    afterBalances = before,
                    missingAmounts = emptyMap(),
                    reason = reason
                )
            }
            wallets[playerId] = next
        }
        return WalletTransactionResult(
            success = true,
            disabled = false,
            beforeBalances = before,
            afterBalances = balances(playerId),
            missingAmounts = emptyMap(),
            reason = reason
        )
    }

    private fun persist(
        player: UUID,
        changes: List<Change>,
        reason: WalletChangeReason?
    ): Boolean {
        val write = database
                .transaction {
                    changes.forEach { (currency, delta, before, after) ->
                        repository.saveBalance(
                            it,
                            player,
                            currency,
                            after
                        )
                        repository.appendTransaction(
                            it,
                            player,
                            currency,
                            delta,
                            before,
                            after,
                            reason,
                        )
                    }
                }
                .whenComplete { _, failure ->
                    if (failure != null) {
                        logger.warn("[Economy] Failed to persist wallet for {}", player, failure)
                    }
                }
        return !write.isCompletedExceptionally
    }

    override fun canAfford(playerId: UUID?, cost: CurrencyCost?): Boolean =
        loaded(playerId) && missing(playerId, cost).isEmpty()

    fun missing(playerId: UUID?, cost: CurrencyCost?): Map<CurrencyId, Long> =
        when {
            cost == null || !loaded(playerId) -> emptyMap()
            else -> buildMap {
                cost.amounts.forEach {
                    if (!it.positive())
                        return@forEach
                    val id = requireNotNull(it.currencyId)
                    val current = balance(playerId, id)
                    if (current < it.amount) put(id, it.amount - current)
                }
            }
        }

}
