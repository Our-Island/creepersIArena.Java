package top.ourisland.creepersiarena.defaultcontent.economy.store

import net.kyori.adventure.text.Component
import org.bukkit.Sound
import org.bukkit.entity.Player
import org.bukkit.inventory.ItemStack
import top.ourisland.creepersiarena.api.ability.IAbilityGate
import top.ourisland.creepersiarena.api.economy.*
import top.ourisland.creepersiarena.api.economy.cosmetic.CosmeticId
import top.ourisland.creepersiarena.api.economy.cosmetic.CosmeticSlot
import top.ourisland.creepersiarena.api.economy.cosmetic.ICosmetic
import top.ourisland.creepersiarena.api.economy.cosmetic.ICosmeticService
import top.ourisland.creepersiarena.api.economy.store.*
import top.ourisland.creepersiarena.api.economy.store.StoreItemState.*
import top.ourisland.creepersiarena.defaultcontent.DefaultContentAbilities
import top.ourisland.creepersiarena.defaultcontent.economy.DefaultCurrencies
import top.ourisland.creepersiarena.defaultcontent.economy.cosmetic.particle.DefaultParticleCosmetics
import top.ourisland.creepersiarena.paper.api.PurchaseRecorder

internal class DefaultParticleStoreItem(
    private val id: StoreItemId,
    private val cosmeticId: CosmeticId,
    private val cosmetic: ICosmetic,
    private val price: CurrencyCost,
    private val wallet: IWalletService,
    private val cosmetics: ICosmeticService,
    private val currencies: ICurrencyRegistry,
    private val abilities: IAbilityGate,
    private val purchases: PurchaseRecorder?,
    private val free: Boolean,
) : IStoreItem {

    override fun id(): StoreItemId =
        id

    override fun icon(context: StoreRenderContext): ItemStack {
        val icon = cosmetic.icon()
        val meta = icon.itemMeta
        if (meta != null) {
            meta.displayName(cosmetic.displayName())
            meta.lore(lore(context))
            icon.itemMeta = meta
        }
        return icon
    }

    override fun state(context: StoreRenderContext): StoreItemState {
        val player = context.player
            ?: return DISABLED
        if (!enabled(player)) {
            return DISABLED
        }
        if (!wallet.loaded(player.uniqueId) || !cosmetics.loaded(player.uniqueId)) {
            return DISABLED
        }

        val selected = cosmetics.selected(
            player.uniqueId,
            CosmeticSlot.PARTICLE_TRAIL
        )
        return when {
            free -> if (selected == null) SELECTED else FREE
            cosmeticId == selected -> SELECTED
            cosmetics.isUnlocked(player.uniqueId, cosmeticId) -> OWNED
            wallet.canAfford(player.uniqueId, price) -> PURCHASABLE
            else -> LOCKED
        }
    }

    override fun click(context: StoreClickContext): StoreClickResult {
        val player = context.player
        if (!enabled(player)) {
            return StoreClickResult.disabled(Component.text("粒子商店或粒子外观已禁用。"))
        }
        if (!wallet.loaded(player.uniqueId) || !cosmetics.loaded(player.uniqueId)) {
            return StoreClickResult.disabled(Component.text("玩家数据仍在加载中，请稍后再试。"))
        }
        if (free || DefaultParticleCosmetics.NONE == cosmeticId) {
            cosmetics.clearSelection(
                player.uniqueId,
                CosmeticSlot.PARTICLE_TRAIL
            )
            playSelect(player)
            return StoreClickResult.selected(
                Component.text("成功选择了 ").append(cosmetic.displayName())
            )
        }
        if (cosmetics.isUnlocked(player.uniqueId, cosmeticId)) {
            cosmetics.select(
                player.uniqueId,
                CosmeticSlot.PARTICLE_TRAIL,
                cosmeticId,
            )
            playSelect(player)
            return StoreClickResult.selected(
                Component.text("成功选择了 ").append(cosmetic.displayName())
            )
        }
        val result = wallet.withdraw(
            player.uniqueId,
            price,
            WalletChangeReason.purchase(id.asString()),
        )
        if (result.disabled) {
            return StoreClickResult.disabled(Component.text("货币系统已禁用。"))
        }
        if (!result.success) {
            playFail(player)
            return StoreClickResult.notEnoughCurrency(missingMessage(result.missingAmounts))
        }
        cosmetics.unlock(
            player.uniqueId,
            cosmeticId
        )
        cosmetics.select(
            player.uniqueId,
            CosmeticSlot.PARTICLE_TRAIL,
            cosmeticId,
        )
        playPurchase(player)
        purchases?.recordPurchaseAsync(
            player.uniqueId,
            DefaultParticleStore.STORE_ID,
            id,
            null,
            "PURCHASED"
        )
        player.server.broadcast(
            Component.text("${player.name} 购买了 ").append(cosmetic.displayName()),
        )
        return StoreClickResult.purchased(
            Component.text("再次点击选择 ").append(cosmetic.displayName()),
        )
    }

    private fun playSelect(player: Player) =
        player.playSound(
            player.location,
            Sound.ENTITY_PLAYER_LEVELUP,
            1.0F,
            2.0F,
        )

    private fun playFail(player: Player) =
        player.playSound(
            player.location,
            Sound.BLOCK_NOTE_BLOCK_DIDGERIDOO,
            1.0F,
            1.0F,
        )

    private fun missingMessage(missing: Map<CurrencyId, Long>): Component {
        if (missing.isEmpty()) return Component.text("余额不足。")
        var out = Component.text("余额不足: ")
        var first = true
        for ((currency, amount) in missing) {
            if (!first) out = out.append(Component.text(", "))
            first = false
            out = out.append(currencyName(currency)).append(Component.text(" 缺少 $amount"))
        }
        return out
    }

    private fun playPurchase(player: Player) =
        player.playSound(
            player.location,
            Sound.ENTITY_ARROW_HIT_PLAYER,
            1.0F,
            1.0F,
        )

    private fun currencyName(id: CurrencyId): Component =
        currencies.currency(id)?.displayName() ?: Component.text(plainName(id))

    private fun lore(context: StoreRenderContext): List<Component> {
        val state = state(context)
        val cost = if (price.freeCost()) "免费" else priceText()
        return listOf(
            Component.text("状态: ${stateText(state)}"),
            Component.text("价格: $cost"),
            Component.text(actionText(state))
        )
    }

    private fun stateText(state: StoreItemState): String =
        when (state) {
            FREE -> "免费"
            LOCKED -> "未拥有"
            PURCHASABLE -> "可购买"
            OWNED -> "已拥有"
            SELECTED -> "已选择"
            DISABLED -> "已禁用"
            HIDDEN -> "隐藏"
        }

    private fun priceText() =
        price.amounts.joinToString(" + ") {
            "${it.amount} ${plainName(requireNotNull(it.currencyId))}"
        }

    private fun actionText(state: StoreItemState): String =
        when (state) {
            FREE, OWNED -> "左键选择"
            PURCHASABLE, LOCKED -> "左键购买"
            SELECTED -> "当前正在使用"
            else -> "不可用"
        }

    private fun enabled(player: Player): Boolean =
        abilities.isEnabled(
            DefaultContentAbilities.PARTICLE_STORE,
            player,
            "particle_store_item"
        ) && abilities.isEnabled(
            DefaultContentAbilities.PARTICLE_COSMETICS,
            player,
            "particle_store_item"
        )

    private fun plainName(id: CurrencyId) =
        when (id) {
            DefaultCurrencies.GUNPOWDER -> "火药"
            DefaultCurrencies.TNT -> "TNT"
            else -> id.asString()
        }

}
