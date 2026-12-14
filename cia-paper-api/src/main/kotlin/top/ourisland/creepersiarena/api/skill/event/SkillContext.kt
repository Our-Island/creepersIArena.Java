package top.ourisland.creepersiarena.api.skill.event

import org.bukkit.entity.Player
import org.bukkit.inventory.ItemStack
import org.bukkit.plugin.Plugin
import top.ourisland.creepersiarena.api.config.ISkillConfigView
import top.ourisland.creepersiarena.api.skill.SkillId

@JvmRecord
data class SkillContext(
    val player: Player?,
    val plugin: Plugin?,
    val event: ISkillEvent,
    val sourceItem: ItemStack?,
    val sourceSkillId: SkillId?,
    val nowTick: Long,
    val skillConfig: ISkillConfigView?
)
