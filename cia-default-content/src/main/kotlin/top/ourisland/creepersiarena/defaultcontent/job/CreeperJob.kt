package top.ourisland.creepersiarena.defaultcontent.job

import org.bukkit.Material
import org.bukkit.inventory.ItemStack
import top.ourisland.creepersiarena.api.annotation.CiaJobDef
import top.ourisland.creepersiarena.defaultcontent.DefaultJobIds
import top.ourisland.creepersiarena.defaultcontent.job.skill.creeper.CreeperSkill
import top.ourisland.creepersiarena.defaultcontent.job.skill.creeper.CrossbowSkill
import top.ourisland.creepersiarena.defaultcontent.job.skill.creeper.FireworksSkill
import top.ourisland.creepersiarena.defaultcontent.job.utils.skillItem

@CiaJobDef(id = DefaultJobIds.CREEPER_VALUE)
class CreeperJob : BuiltinJob(
    JobEquipment.CREEPER,
    CreeperSkill::class,
    CrossbowSkill::class,
    FireworksSkill::class
) {

    override fun display(): ItemStack =
        skillItem(
            Material.REDSTONE,
            "苦力怕",
            listOf("✎ 高额爆炸伤害与 AOE 同存"),
        )

}
