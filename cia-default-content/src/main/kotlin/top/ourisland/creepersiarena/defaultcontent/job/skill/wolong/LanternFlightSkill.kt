package top.ourisland.creepersiarena.defaultcontent.job.skill.wolong

import org.bukkit.Material
import org.bukkit.Particle
import org.bukkit.entity.ArmorStand
import org.bukkit.potion.PotionEffect
import org.bukkit.potion.PotionEffectType
import top.ourisland.creepersiarena.api.annotation.CiaSkillDef
import top.ourisland.creepersiarena.api.skill.ISkillExecutor
import top.ourisland.creepersiarena.api.skill.ISkillIcon
import top.ourisland.creepersiarena.api.skill.SkillType
import top.ourisland.creepersiarena.api.skill.event.Triggers
import top.ourisland.creepersiarena.defaultcontent.DefaultJobIds
import top.ourisland.creepersiarena.defaultcontent.job.utils.CombatSkill
import top.ourisland.creepersiarena.defaultcontent.job.utils.skillItem
import top.ourisland.creepersiarena.paper.api.PaperTasks

@CiaSkillDef(
    id = "cia:wolong/sky_lantern",
    job = DefaultJobIds.WOLONG_VALUE,
    type = SkillType.ACTIVE,
    slot = 1,
    defaultCooldown = 14
)
internal class LanternFlightSkill : CombatSkill() {

    override fun triggers() =
        listOf(Triggers.interactRightClick())

    override fun icon() =
        ISkillIcon {
            skillItem(
                Material.LANTERN,
                "孔明灯",
                listOf(
                    "✎ 释放一个缓缓升空的孔明灯",
                    "✎ 周围敌人会被发光并减速",
                    "❃ 右键使用",
                    "❃ 14 秒冷却"
                ),
            )
        }

    override fun executor() =
        ISkillExecutor { context, _ ->
            val player = requireNotNull(context.player)
            val stand = player.world.spawn(
                player.location.add(0.0, 1.1, 0.0),
                ArmorStand::class.java,
            ) @Suppress("UsePropertyAccessSyntax") { stand ->
                stand.isInvisible = true
                stand.isMarker = true
                stand.setGravity(false)
                stand.equipment.setHelmet(org.bukkit.inventory.ItemStack(Material.LANTERN))
            }
            val plugin = requireNotNull(context.plugin)
            var life = 0
            PaperTasks.of(plugin).repeating(
                stand,
                step@{ ownedStand, task ->
                    if (!ownedStand.isValid || life >= 100) {
                        task.close()
                        if (ownedStand.isValid) ownedStand.remove()
                        return@step
                    }
                    ownedStand.teleport(ownedStand.location.add(0.0, 0.04, 0.0))
                    ownedStand.world.spawnParticle(
                        Particle.END_ROD,
                        ownedStand.location.add(0.0, 0.4, 0.0),
                        3,
                        0.08,
                        0.08,
                        0.08,
                        0.01,
                    )
                    nearbyOtherPlayers(player, 5.0).forEach { target ->
                        target.addPotionEffect(
                            PotionEffect(
                                PotionEffectType.GLOWING,
                                30,
                                0,
                                true,
                                false,
                                false
                            ),
                        )
                        target.addPotionEffect(
                            PotionEffect(
                                PotionEffectType.SLOWNESS,
                                30,
                                0,
                                true,
                                false,
                                false
                            ),
                        )
                    }
                    life += 2
                },
                null,
                1L,
                2L,
            )
        }

}
