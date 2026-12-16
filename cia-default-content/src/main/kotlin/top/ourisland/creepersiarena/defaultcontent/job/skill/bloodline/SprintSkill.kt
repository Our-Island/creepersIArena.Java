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
    id = "cia:bloodline/sprint",
    job = DefaultJobIds.BLOODLINE_VALUE,
    type = SkillType.ACTIVE,
    slot = 3,
    defaultCooldown = 4
)
class SprintSkill : ISkillDefinition {

    override fun triggers(): List<ITrigger> =
        listOf(Triggers.interactRightClick())

    override fun icon(): ISkillIcon =
        ISkillIcon {
            skillItem(
                Material.YELLOW_DYE,
                "疾速力",
                listOf("✎ 短时间爆发加速", "❃ 右键使用", "❃ 4 秒冷却"),
            )
        }

    override fun executor(): ISkillExecutor =
        ISkillExecutor { context, _ ->
            val player = requireNotNull(context.player)
            val direction = player.location.direction.setY(0).normalize()
            player.velocity = direction.multiply(1.35).setY(maxOf(0.1, player.velocity.y))
            player.addPotionEffect(
                PotionEffect(
                    PotionEffectType.SPEED,
                    10,
                    3,
                    true,
                    false,
                    false
                ),
            )
            player.addPotionEffect(
                PotionEffect(
                    PotionEffectType.DOLPHINS_GRACE,
                    10,
                    0,
                    true,
                    false,
                    false,
                ),
            )
        }

}
