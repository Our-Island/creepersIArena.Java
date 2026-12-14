package top.ourisland.creepersiarena.api.job

import org.bukkit.inventory.ItemStack
import top.ourisland.creepersiarena.api.game.team.TeamId
import top.ourisland.creepersiarena.api.metadata.JobMetadata

interface IJob {

    fun id(): JobId =
        JobMetadata.of(javaClass).id

    fun enabled(): Boolean =
        JobMetadata.of(javaClass).enabledByDefault

    fun display(): ItemStack

    /** Boots through helmet in Bukkit order. A null team selects default colours. */
    fun armorTemplate(team: TeamId?): Array<ItemStack?>?

    /** Nine slots before skill icons are applied. Empty slots contain null. */
    fun hotbarTemplate(team: TeamId?): Array<ItemStack?>? =
        arrayOfNulls(9)

}
