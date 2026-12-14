package top.ourisland.creepersiarena.api.economy.store

import org.bukkit.entity.Player

@JvmRecord
data class StoreClickContext(
    val player: Player,
    val store: StoreDefinition,
    val storeService: IStoreService
)
