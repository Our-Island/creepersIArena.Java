package top.ourisland.creepersiarena.defaultcontent.job

import org.bukkit.Material
import org.bukkit.inventory.ItemStack
import top.ourisland.creepersiarena.api.annotation.CiaJobDef
import top.ourisland.creepersiarena.defaultcontent.DefaultJobIds
import top.ourisland.creepersiarena.defaultcontent.job.skill.golem.GolemStoneformSkill
import top.ourisland.creepersiarena.defaultcontent.job.skill.golem.RiftFangsSkill
import top.ourisland.creepersiarena.defaultcontent.job.utils.skillItem

@CiaJobDef(id = DefaultJobIds.GOLEM_VALUE)
class GolemJob : BuiltinJob(
    JobEquipment.GOLEM,
    GolemStoneformSkill::class,
    RiftFangsSkill::class
) {

    override fun display(): ItemStack =
        skillItem(
            Material.DIAMOND_AXE,
            "戈仑石人",
            listOf("✎ 高伤害低攻速，有一定抗击打能力"),
        )

}
