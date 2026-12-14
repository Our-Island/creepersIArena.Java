package top.ourisland.creepersiarena.api.economy.store

import org.bukkit.entity.Player

interface IStoreService {

    fun openStore(player: Player?, storeId: StoreId?): Boolean

    fun openItem(
        player: Player?,
        storeId: StoreId?,
        itemId: StoreItemId?
    ): Boolean

    fun refresh(player: Player?)

}
