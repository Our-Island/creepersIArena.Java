package top.ourisland.creepersiarena.defaultcontent.job.skill.bloodline

import org.bukkit.Material
import org.bukkit.Particle
import org.bukkit.potion.PotionEffect
import org.bukkit.potion.PotionEffectType
import top.ourisland.creepersiarena.api.annotation.CiaSkillDef
import top.ourisland.creepersiarena.api.skill.ISkillExecutor
import top.ourisland.creepersiarena.api.skill.ISkillIcon
import top.ourisland.creepersiarena.api.skill.SkillType
import top.ourisland.creepersiarena.api.skill.event.Triggers
import top.ourisland.creepersiarena.defaultcontent.DefaultJobIds
import top.ourisland.creepersiarena.defaultcontent.game.death.DefaultContentDeathCauses
import top.ourisland.creepersiarena.defaultcontent.job.utils.CombatSkill
import top.ourisland.creepersiarena.defaultcontent.job.utils.skillItem
import top.ourisland.creepersiarena.paper.api.PaperTasks

@CiaSkillDef(
    id = "cia:bloodline/blood_orb",
    job = DefaultJobIds.BLOODLINE_VALUE,
    type = SkillType.ACTIVE,
    slot = 1,
    defaultCooldown = 13
)
internal class BloodOrbSkill : CombatSkill() {

    override fun triggers() = listOf(Triggers.interactRightClick())

    override fun icon() = ISkillIcon {
        skillItem(
            Material.MAGMA_CREAM,
            "吸血魔珠",
            listOf(
                "✎ 连续发射 6 次吸血脉冲",
                "✎ 命中越多，获得越多临时生命",
                "❃ 右键使用",
                "❃ 13 秒冷却",
            ),
        )
    }

    override fun executor() = ISkillExecutor { context, _ ->
        val player = requireNotNull(context.player)
        val plugin = requireNotNull(context.plugin)
        var waves = 0
        var hits = 0
        PaperTasks.of(plugin).repeating(
            player,
            step@{ currentPlayer, task ->
                if (!currentPlayer.isOnline || waves >= 6) {
                    task.close()
                    val bonus = minOf(12.0, hits * 2.0)
                    if (bonus > 0) {
                        val applied = maxOf(currentPlayer.absorptionAmount, bonus)
                        currentPlayer.absorptionAmount = applied
                        PaperTasks.of(plugin).later(
                            currentPlayer,
                            { onlinePlayer, _ ->
                                if (onlinePlayer.isOnline && onlinePlayer.absorptionAmount <= applied + 0.01) {
                                    onlinePlayer.absorptionAmount = 0.0
                                }
                            },
                            null,
                            100L,
                        )
                    }
                    return@step
                }
                val target = rayOtherPlayer(currentPlayer, 14.0, 1.2)
                currentPlayer.world.spawnParticle(
                    Particle.CRIT,
                    currentPlayer.eyeLocation.add(
                        currentPlayer.eyeLocation.direction.multiply(1.2),
                    ),
                    8,
                    0.1,
                    0.1,
                    0.1,
                    0.0,
                )
                if (target != null) {
                    damage(
                        currentPlayer,
                        target,
                        1.0,
                        DefaultContentDeathCauses.bloodlineSkill1,
                    )
                    glow(target, 20)
                    currentPlayer.addPotionEffect(
                        PotionEffect(PotionEffectType.STRENGTH, 20, 0, true, false, false),
                    )
                    hits++
                }
                waves++
            },
            null,
            1L,
            7L,
        )
    }
}
