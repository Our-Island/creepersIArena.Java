package top.ourisland.creepersiarena.api.economy.cosmetic

import net.kyori.adventure.text.Component
import org.bukkit.inventory.ItemStack

interface ICosmetic {

    fun id(): CosmeticId

    fun slot(): CosmeticSlot

    fun displayName(): Component

    fun icon(): ItemStack

}
