package top.ourisland.creepersiarena.defaultcontent.job

import org.bukkit.Material
import org.bukkit.inventory.ItemStack
import top.ourisland.creepersiarena.api.annotation.CiaJobDef
import top.ourisland.creepersiarena.defaultcontent.DefaultJobIds
import top.ourisland.creepersiarena.defaultcontent.job.skill.moison.BlowgunSkill
import top.ourisland.creepersiarena.defaultcontent.job.skill.moison.PoisonVolleySkill
import top.ourisland.creepersiarena.defaultcontent.job.skill.moison.ShadowstepSkill
import top.ourisland.creepersiarena.defaultcontent.job.skill.moison.SpectralReserveSkill
import top.ourisland.creepersiarena.defaultcontent.job.utils.skillItem

@CiaJobDef(id = DefaultJobIds.MOISON_VALUE)
class MoisonJob : BuiltinJob(
    JobEquipment.MOISON,
    BlowgunSkill::class,
    PoisonVolleySkill::class,
    ShadowstepSkill::class,
    SpectralReserveSkill::class
) {

    override fun display(): ItemStack =
        skillItem(
            Material.DISPENSER,
            "莫桑",
            listOf("✎ 使用机关发射箭矢"),
        )

}
