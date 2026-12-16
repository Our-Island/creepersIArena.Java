package top.ourisland.creepersiarena.defaultcontent.job.skill.ysahan

import org.bukkit.Material
import org.bukkit.potion.PotionEffect
import org.bukkit.potion.PotionEffectType
import top.ourisland.creepersiarena.api.annotation.CiaSkillDef
import top.ourisland.creepersiarena.api.skill.ISkillExecutor
import top.ourisland.creepersiarena.api.skill.ISkillIcon
import top.ourisland.creepersiarena.api.skill.SkillType
import top.ourisland.creepersiarena.api.skill.event.Triggers
import top.ourisland.creepersiarena.defaultcontent.DefaultJobIds
import top.ourisland.creepersiarena.defaultcontent.job.utils.CombatSkill
import top.ourisland.creepersiarena.defaultcontent.job.utils.safeForwardBlink
import top.ourisland.creepersiarena.defaultcontent.job.utils.skillItem
import top.ourisland.creepersiarena.paper.api.PaperTasks

@CiaSkillDef(
    id = "cia:ysahan/pumpkin_trick",
    job = DefaultJobIds.YSAHAN_VALUE,
    type = SkillType.ACTIVE,
    slot = 1,
    defaultCooldown = 7
)
internal class PumpkinTrickSkill : CombatSkill() {

    override fun triggers() =
        listOf(Triggers.interactRightClick())

    override fun icon() =
        ISkillIcon {
            skillItem(
                Material.JACK_O_LANTERN,
                "南瓜惊喜",
                listOf(
                    "✎ 致盲附近敌人并闪现到前方",
                    "✎ 获得短暂隐身",
                    "❃ 右键使用",
                    "❃ 7 秒冷却"
                ),
            )
        }

    override fun executor() =
        ISkillExecutor { context, _ ->
            val player = requireNotNull(context.player)
            nearbyOtherPlayers(player, 4.0).forEach { target ->
                target.addPotionEffect(
                    PotionEffect(
                        PotionEffectType.BLINDNESS,
                        40,
                        0,
                        true,
                        false,
                        false
                    ),
                )
                target.addPotionEffect(
                    PotionEffect(
                        PotionEffectType.GLOWING,
                        20,
                        0,
                        true,
                        false,
                        false
                    ),
                )
            }
            val dest = player.safeForwardBlink(3.0)
            val saved = player.inventory.armorContents.clone()
            player.teleport(dest)
            player.addPotionEffect(
                PotionEffect(
                    PotionEffectType.INVISIBILITY,
                    50,
                    0,
                    true,
                    false,
                    false,
                ),
            )
            player.inventory.setHelmet(null)
            player.inventory.setChestplate(null)
            PaperTasks.of(requireNotNull(context.plugin)).later(
                player,
                step@{ onlinePlayer, _ ->
                    if (!onlinePlayer.isOnline) return@step
                    val armor = onlinePlayer.inventory.armorContents
                    armor[2] = saved[2]
                    armor[3] = saved[3]
                    onlinePlayer.inventory.armorContents = armor
                },
                null,
                50L,
            )
        }

}
