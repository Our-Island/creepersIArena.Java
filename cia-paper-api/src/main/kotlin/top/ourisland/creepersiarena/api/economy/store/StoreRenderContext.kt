package top.ourisland.creepersiarena.api.economy.store

import org.bukkit.entity.Player

@JvmRecord
data class StoreRenderContext(
    val player: Player?,
    val store: StoreDefinition,
    val page: Int
)
