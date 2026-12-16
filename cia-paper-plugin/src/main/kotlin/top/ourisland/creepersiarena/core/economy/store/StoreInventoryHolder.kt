package top.ourisland.creepersiarena.core.economy.store

import org.bukkit.inventory.Inventory
import org.bukkit.inventory.InventoryHolder
import top.ourisland.creepersiarena.api.economy.store.StoreId

class StoreInventoryHolder(
    val storeId: StoreId,
    val page: Int
) : InventoryHolder {

    private lateinit var backingInventory: Inventory

    fun attach(inventory: Inventory) {
        backingInventory = inventory
    }

    override fun getInventory(): Inventory =
        backingInventory

}
