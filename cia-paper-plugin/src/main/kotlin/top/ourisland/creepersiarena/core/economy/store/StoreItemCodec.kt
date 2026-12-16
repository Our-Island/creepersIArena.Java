package top.ourisland.creepersiarena.core.economy.store

import org.bukkit.NamespacedKey
import org.bukkit.inventory.ItemStack
import org.bukkit.plugin.Plugin
import top.ourisland.creepersiarena.api.economy.store.StoreId
import top.ourisland.creepersiarena.api.economy.store.StoreItemId
import top.ourisland.creepersiarena.paper.api.CiaIdPdcCodec

class StoreItemCodec(plugin: Plugin) {

    private val storeIdKey = NamespacedKey(plugin, "store_id")
    private val itemIdKey = NamespacedKey(plugin, "store_item_id")

    fun mark(item: ItemStack?, storeId: StoreId?, itemId: StoreItemId?) {
        if (item == null || storeId == null || itemId == null) return
        val meta = item.itemMeta
        if (meta == null) return
        val pdc = meta.persistentDataContainer
        CiaIdPdcCodec.write(pdc, storeIdKey, storeId)
        CiaIdPdcCodec.write(pdc, itemIdKey, itemId)
        item.itemMeta = meta
    }

    fun readStoreId(item: ItemStack?): StoreId? =
        when {
            item == null || !item.hasItemMeta() -> null
            else -> CiaIdPdcCodec.read(
                item.itemMeta.persistentDataContainer,
                storeIdKey,
                StoreId::of,
            )
        }

    fun readItemId(item: ItemStack?): StoreItemId? =
        when {
            item == null || !item.hasItemMeta() -> null
            else -> CiaIdPdcCodec.read(
                item.itemMeta.persistentDataContainer,
                itemIdKey,
                StoreItemId::of,
            )
        }

}
