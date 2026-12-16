package top.ourisland.creepersiarena.defaultcontent.job

import org.bukkit.Material
import org.bukkit.inventory.ItemStack
import top.ourisland.creepersiarena.api.annotation.CiaJobDef
import top.ourisland.creepersiarena.defaultcontent.DefaultJobIds
import top.ourisland.creepersiarena.defaultcontent.job.skill.bloodline.BloodOrbSkill
import top.ourisland.creepersiarena.defaultcontent.job.skill.bloodline.LeapSkill
import top.ourisland.creepersiarena.defaultcontent.job.skill.bloodline.SprintSkill
import top.ourisland.creepersiarena.defaultcontent.job.utils.skillItem

@CiaJobDef(id = DefaultJobIds.BLOODLINE_VALUE)
class BloodlineJob : BuiltinJob(
    JobEquipment.BLOODLINE,
    BloodOrbSkill::class,
    LeapSkill::class,
    SprintSkill::class
) {

    override fun display(): ItemStack =
        skillItem(
            Material.MAGMA_CREAM,
            "血嗣",
            listOf("✎ 吸血转化为临时血量"),
        )

}
