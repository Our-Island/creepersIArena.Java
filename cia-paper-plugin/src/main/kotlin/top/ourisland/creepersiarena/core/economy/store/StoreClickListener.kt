package top.ourisland.creepersiarena.core.economy.store

import org.bukkit.entity.Player
import org.bukkit.event.EventHandler
import org.bukkit.event.Listener
import org.bukkit.event.inventory.InventoryClickEvent
import org.bukkit.event.inventory.InventoryCloseEvent
import top.ourisland.creepersiarena.api.economy.store.StoreClickContext

class StoreClickListener(
    private val registry: StoreRegistry,
    private val service: StoreService,
) : Listener {

    @EventHandler
    fun onClick(event: InventoryClickEvent) {
        val player = event.whoClicked as? Player ?: return
        val item = event.currentItem
        val storeId = service.codec.readStoreId(item) ?: return
        val itemId = service.codec.readItemId(item) ?: return
        event.isCancelled = true
        val store = registry.store(storeId) ?: return
        val entry = registry.item(storeId, itemId) ?: return
        val result = entry.click(StoreClickContext(player, store, service))
        result.message()?.let { player.sendMessage(it) }
        if (result.refresh()) service.refresh(player)
    }

    @EventHandler
    fun onClose(event: InventoryCloseEvent) {
        service.clearOpen(event.player as? Player)
    }

}
