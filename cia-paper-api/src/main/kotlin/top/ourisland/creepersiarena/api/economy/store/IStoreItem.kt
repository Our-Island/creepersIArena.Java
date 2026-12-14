package top.ourisland.creepersiarena.api.economy.store

import org.bukkit.inventory.ItemStack

interface IStoreItem {

    fun id(): StoreItemId

    fun icon(context: StoreRenderContext): ItemStack?

    fun state(context: StoreRenderContext): StoreItemState

    fun click(context: StoreClickContext): StoreClickResult

}
