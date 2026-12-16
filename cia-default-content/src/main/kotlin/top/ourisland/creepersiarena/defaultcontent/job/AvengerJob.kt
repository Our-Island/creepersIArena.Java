package top.ourisland.creepersiarena.defaultcontent.job

import org.bukkit.Material
import org.bukkit.attribute.Attribute
import org.bukkit.attribute.AttributeModifier
import org.bukkit.inventory.EquipmentSlot
import org.bukkit.inventory.ItemStack
import org.bukkit.inventory.meta.trim.TrimPattern
import top.ourisland.creepersiarena.api.annotation.CiaJobDef
import top.ourisland.creepersiarena.api.game.team.TeamId
import top.ourisland.creepersiarena.defaultcontent.DefaultJobIds
import top.ourisland.creepersiarena.defaultcontent.job.skill.avenger.BloodBlinkSkill
import top.ourisland.creepersiarena.defaultcontent.job.skill.avenger.RevengeGraspSkill
import top.ourisland.creepersiarena.defaultcontent.job.utils.*

@CiaJobDef(id = DefaultJobIds.AVENGER_VALUE)
class AvengerJob : BuiltinJob(
    JobEquipment.AVENGER,
    BloodBlinkSkill::class,
    RevengeGraspSkill::class
) {

    override fun display(): ItemStack =
        skillItem(
            Material.IRON_SWORD,
            "复仇者",
            listOf("✎ 控制血量获得高伤害"),
        )

    companion object {

        fun buildWeapon(revenge: Boolean): ItemStack =
            if (revenge) weapon(
                Material.IRON_SWORD,
                "复仇之刃",
                listOf("✎ 伤害 7 / 攻速 1.4 / 暴击仅额外 + 0.5", "❃ 左键使用"),
                damage = 6.0,
                speed = -2.6
            ) else weapon(
                Material.IRON_SWORD,
                "愤怒之刃",
                listOf("✎ 伤害 4 / 攻速 1.4", "❃ 左键使用"),
                damage = 3.0,
                speed = -2.6
            )

        fun buildChest(team: TeamId?, rageArmor: Boolean): ItemStack =
            when (rageArmor) {
                true -> armor(
                    Material.IRON_CHESTPLATE,
                    "不灭之甲",
                    listOf(
                        "✎ 怒气...不灭...",
                        "❈ 护甲 + 6",
                    ),
                    trimMaterial = trimMaterialForTeam(team),
                    trimPattern = TrimPattern.RIB,
                    modifiers = listOf(
                        ModifierSpec(
                            Attribute.ARMOR,
                            6.0,
                            AttributeModifier.Operation.ADD_NUMBER,
                            EquipmentSlot.CHEST,
                            "cia_avenger_blood_armor",
                        ),
                    ),
                )

                false -> armor(
                    Material.CHAINMAIL_CHESTPLATE,
                    "锁甲",
                    listOf("✎ 战斗用轻甲"),
                    trimMaterial = trimMaterialForTeam(team),
                    trimPattern = TrimPattern.RIB,
                    modifiers = emptyList(),
                )
            }

        fun buildHelmet(revenge: Boolean): ItemStack =
            when (revenge) {
                true -> armor(
                    Material.CALIBRATED_SCULK_SENSOR,
                    "复仇面具",
                    listOf("✎ 不灭......"),
                )

                false -> armor(
                    Material.SCULK_SENSOR,
                    "面具",
                    listOf("✎ 压制着怒火"),
                )
            }

    }

}
