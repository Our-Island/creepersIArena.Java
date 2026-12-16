package top.ourisland.creepersiarena.defaultcontent.job.skill.bloodline

import org.bukkit.Material
import org.bukkit.potion.PotionEffect
import org.bukkit.potion.PotionEffectType
import top.ourisland.creepersiarena.api.annotation.CiaSkillDef
import top.ourisland.creepersiarena.api.skill.ISkillDefinition
import top.ourisland.creepersiarena.api.skill.ISkillExecutor
import top.ourisland.creepersiarena.api.skill.ISkillIcon
import top.ourisland.creepersiarena.api.skill.SkillType
import top.ourisland.creepersiarena.api.skill.event.ITrigger
import top.ourisland.creepersiarena.api.skill.event.Triggers
import top.ourisland.creepersiarena.defaultcontent.DefaultJobIds
import top.ourisland.creepersiarena.defaultcontent.job.utils.skillItem

@CiaSkillDef(
    id = "cia:bloodline/leap",
    job = DefaultJobIds.BLOODLINE_VALUE,
    type = SkillType.ACTIVE,
    slot = 2,
    defaultCooldown = 9
)
class LeapSkill : ISkillDefinition {

    override fun triggers(): List<ITrigger> =
        listOf(
            Triggers.interactRightClick(),
            Triggers.interactLeftClick(),
        )

    override fun icon(): ISkillIcon =
        ISkillIcon {
            skillItem(
                Material.RED_DYE,
                "弹跳力",
                listOf("✎ 短距离垂直弹射", "❃ 左键或右键使用", "❃ 9 秒冷却"),
            )
        }

    override fun executor(): ISkillExecutor =
        ISkillExecutor { context, _ ->
            val player = requireNotNull(context.player)
            val velocity = player.velocity
            velocity.setY(maxOf(0.9, velocity.y + 0.9))
            player.velocity = velocity
            player.addPotionEffect(
                PotionEffect(
                    PotionEffectType.SLOW_FALLING,
                    20,
                    0,
                    true,
                    false,
                    false,
                ),
            )
        }

}
