package top.ourisland.creepersiarena.core.economy.store

import net.kyori.adventure.text.Component
import org.bukkit.Bukkit
import org.bukkit.Material
import org.bukkit.entity.Player
import org.bukkit.inventory.ItemStack
import top.ourisland.creepersiarena.api.ability.CoreAbilities
import top.ourisland.creepersiarena.api.ability.IAbilityGate
import top.ourisland.creepersiarena.api.economy.store.*
import java.util.*
import java.util.concurrent.ConcurrentHashMap

class StoreService(
    private val registry: StoreRegistry,
    @get:JvmName("codec") val codec: StoreItemCodec,
    private val abilities: IAbilityGate,
) : IStoreService {

    private val openStores = ConcurrentHashMap<UUID, StoreId>()

    fun clearOpen(player: Player?) {
        if (player != null)
            openStores.remove(player.uniqueId)
    }

    override fun openStore(player: Player?, storeId: StoreId?) =
        open(player, storeId, null)

    override fun openItem(
        player: Player?,
        storeId: StoreId?,
        itemId: StoreItemId?
    ): Boolean =
        if (itemId != null && registry.item(storeId, itemId) == null && player != null) {
            player.sendMessage(Component.text("Unknown store item: ${itemId.asString()}"))
            false
        } else {
            open(player, storeId, itemId)
        }

    private fun open(
        player: Player?,
        id: StoreId?,
        focus: StoreItemId?
    ): Boolean {
        if (player == null || id == null)
            return false

        if (!abilities.isEnabled(CoreAbilities.STORE_UI, player, "store_open")) {
            return reject(player, "Store UI is disabled.")
        }

        val store = registry.store(id)
            ?: return reject(player, "Unknown store: ${id.asString()}")

        val holder = StoreInventoryHolder(id, 0)
        val inventory = Bukkit.createInventory(
            holder,
            store.rows() * 9,
            store.title()
        ).also(holder::inventory)

        val context = StoreRenderContext(player, store, 0)
        visibleItems(registry.items(id), context, focus)
                .take(inventory.size)
                .forEachIndexed { slot, item ->
                    val icon = item.icon(context)?.takeUnless { it.type.isAir }
                        ?: ItemStack(Material.BARRIER)
                    codec.mark(icon, id, item.id())
                    inventory.setItem(slot, icon)
                }

        openStores[player.uniqueId] = id
        player.openInventory(inventory)
        return true
    }

    private fun reject(player: Player, message: String): Boolean {
        player.sendMessage(Component.text(message))
        return false
    }

    override fun refresh(player: Player?) {
        if (player == null) return
        openStore(player, openStores[player.uniqueId] ?: return)
    }

}

internal fun visibleItems(
    items: Collection<IStoreItem>,
    context: StoreRenderContext,
    focus: StoreItemId?,
): List<IStoreItem> =
    items.filterNot {
        it.state(context) == StoreItemState.HIDDEN
    }.let { visible ->
        when (focus) {
            null -> visible
            else -> visible.sortedByDescending { it.id() == focus }
        }
    }
