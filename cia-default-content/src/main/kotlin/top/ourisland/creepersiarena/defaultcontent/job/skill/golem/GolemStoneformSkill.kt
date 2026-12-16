package top.ourisland.creepersiarena.defaultcontent.job.skill.golem

import org.bukkit.Material
import org.bukkit.attribute.Attribute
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
import top.ourisland.creepersiarena.paper.api.AttributeUtils
import top.ourisland.creepersiarena.paper.api.EntityStateUtils
import top.ourisland.creepersiarena.paper.api.PaperTasks

@CiaSkillDef(
    id = "cia:golem/stoneform",
    job = DefaultJobIds.GOLEM_VALUE,
    type = SkillType.ACTIVE,
    slot = 1,
    defaultCooldown = 10
)
class GolemStoneformSkill : ISkillDefinition {

    override fun triggers(): List<ITrigger> =
        listOf(Triggers.interactRightClick())

    override fun icon(): ISkillIcon =
        ISkillIcon {
            skillItem(
                Material.CRYING_OBSIDIAN,
                "石化",
                listOf(
                    "✎ 3 秒内大幅减少击退",
                    "✎ 获得强化跳跃",
                    "❃ 右键使用",
                    "❃ 10 秒冷却"
                ),
            )
        }

    override fun executor(): ISkillExecutor =
        ISkillExecutor { context, _ ->
            val player = requireNotNull(context.player)
            val previous = AttributeUtils.baseValue(
                player,
                Attribute.KNOCKBACK_RESISTANCE
            )
            if (previous != null) {
                AttributeUtils.setBaseValue(
                    player,
                    1.0,
                    Attribute.KNOCKBACK_RESISTANCE
                )
            }
            EntityStateUtils.applyHiddenEffect(
                player,
                PotionEffectType.JUMP_BOOST,
                60,
                4
            )
            val plugin = requireNotNull(context.plugin)
            PaperTasks.of(plugin).later(
                player,
                step@{ onlinePlayer, _ ->
                    if (previous != null) {
                        AttributeUtils.setBaseValue(
                            onlinePlayer,
                            previous,
                            Attribute.KNOCKBACK_RESISTANCE
                        )
                    }
                },
                null,
                60L,
            )
        }

}
