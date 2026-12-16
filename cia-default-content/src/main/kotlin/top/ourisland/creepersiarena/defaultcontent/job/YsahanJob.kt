package top.ourisland.creepersiarena.defaultcontent.job

import org.bukkit.Material
import org.bukkit.inventory.ItemStack
import top.ourisland.creepersiarena.api.annotation.CiaJobDef
import top.ourisland.creepersiarena.defaultcontent.DefaultJobIds
import top.ourisland.creepersiarena.defaultcontent.job.skill.ysahan.PumpkinTrickSkill
import top.ourisland.creepersiarena.defaultcontent.job.skill.ysahan.WhaleSkill
import top.ourisland.creepersiarena.defaultcontent.job.skill.ysahan.YouThoughtItWasMeSkill
import top.ourisland.creepersiarena.defaultcontent.job.utils.skillItem

@CiaJobDef(id = DefaultJobIds.YSAHAN_VALUE)
class YsahanJob : BuiltinJob(
    JobEquipment.YSAHAN,
    PumpkinTrickSkill::class,
    WhaleSkill::class,
    YouThoughtItWasMeSkill::class
) {

    override fun display(): ItemStack =
        skillItem(
            Material.FISHING_ROD,
            "鱼嘶瀚",
            listOf("✎ 击退与拉扯，隐身与变大"),
        )

}
