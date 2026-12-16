package top.ourisland.creepersiarena.defaultcontent.job

import org.bukkit.Material
import org.bukkit.enchantments.Enchantment
import org.bukkit.inventory.ItemStack
import top.ourisland.creepersiarena.api.annotation.CiaJobDef
import top.ourisland.creepersiarena.defaultcontent.DefaultJobIds
import top.ourisland.creepersiarena.defaultcontent.job.skill.wolong.FanDashSkill
import top.ourisland.creepersiarena.defaultcontent.job.skill.wolong.LanternFlightSkill
import top.ourisland.creepersiarena.defaultcontent.job.skill.wolong.RepeatingCrossbowSkill
import top.ourisland.creepersiarena.defaultcontent.job.skill.wolong.StratagemEmptyFortSkill
import top.ourisland.creepersiarena.defaultcontent.job.utils.skillItem
import top.ourisland.creepersiarena.defaultcontent.job.utils.weapon

@CiaJobDef(id = DefaultJobIds.WOLONG_VALUE)
class WolongJob : BuiltinJob(
    JobEquipment.WOLONG,
    FanDashSkill::class,
    LanternFlightSkill::class,
    RepeatingCrossbowSkill::class,
    StratagemEmptyFortSkill::class
) {

    override fun display(): ItemStack =
        skillItem(
            Material.BRUSH,
            "卧龙",
            listOf("✎ 近战远程都有一技之长"),
        )

    companion object {

        fun buildFan(): ItemStack =
            weapon(
                Material.BRUSH,
                "朱雀羽扇",
                listOf(
                    "❈ 附魔 火焰附加 Ⅰ",
                    "✎ 伤害 4 / 攻速 1.2",
                    "❃ 左键使用",
                    "",
                    "✎ 先向后移动，后向前方弹跳",
                    "❃ 右键使用",
                    "❃ 5 秒冷却",
                ),
                damage = 3.0,
                speed = -2.8,
                enchants = mapOf(Enchantment.FIRE_ASPECT to 1)
            )

    }

}
