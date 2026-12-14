package top.ourisland.creepersiarena.api.economy

import net.kyori.adventure.text.Component
import org.bukkit.inventory.ItemStack

interface ICurrency {

    fun id(): CurrencyId

    fun displayName(): Component

    fun icon(): ItemStack

}
