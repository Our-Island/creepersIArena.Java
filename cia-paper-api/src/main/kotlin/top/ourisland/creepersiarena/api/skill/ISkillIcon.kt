package top.ourisland.creepersiarena.api.skill

import org.bukkit.entity.Player
import org.bukkit.inventory.ItemStack

fun interface ISkillIcon {

    /** Return a viewer-specific stack whose metadata can be changed independently. */
    fun buildIcon(player: Player): ItemStack?

}
