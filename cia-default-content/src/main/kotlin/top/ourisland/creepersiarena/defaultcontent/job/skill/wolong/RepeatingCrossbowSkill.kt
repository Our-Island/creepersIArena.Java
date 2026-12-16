package top.ourisland.creepersiarena.defaultcontent.job.skill.wolong

import net.kyori.adventure.text.Component
import org.bukkit.Material
import org.bukkit.entity.AbstractArrow
import org.bukkit.entity.Arrow
import org.bukkit.entity.SpectralArrow
import org.bukkit.inventory.ItemStack
import org.bukkit.inventory.meta.CrossbowMeta
import top.ourisland.creepersiarena.api.annotation.CiaSkillDef
import top.ourisland.creepersiarena.api.skill.ISkillDefinition
import top.ourisland.creepersiarena.api.skill.ISkillExecutor
import top.ourisland.creepersiarena.api.skill.ISkillIcon
import top.ourisland.creepersiarena.api.skill.SkillType
import top.ourisland.creepersiarena.api.skill.event.ITrigger
import top.ourisland.creepersiarena.api.skill.event.Triggers
import top.ourisland.creepersiarena.defaultcontent.DefaultJobIds
import top.ourisland.creepersiarena.defaultcontent.game.death.BuiltinDamageAttributionMarker
import top.ourisland.creepersiarena.defaultcontent.game.death.DefaultContentDeathCauses
import top.ourisland.creepersiarena.defaultcontent.job.utils.hideFlags
import top.ourisland.creepersiarena.paper.api.PaperTasks

@CiaSkillDef(
    id = "cia:wolong/repeating_crossbow",
    job = DefaultJobIds.WOLONG_VALUE,
    type = SkillType.ACTIVE,
    slot = 2,
    defaultCooldown = 20
)
class RepeatingCrossbowSkill : ISkillDefinition {

    override fun triggers(): List<ITrigger> =
        listOf(Triggers.interactRightClick())

    override fun icon(): ISkillIcon =
        ISkillIcon {
            val item = ItemStack(Material.CROSSBOW)
            val meta = item.itemMeta
            if (meta is CrossbowMeta) {
                meta.isUnbreakable = true
                meta.displayName(Component.text("诸葛连弩"))
                meta.lore(
                    listOf(
                        "✎ 自动发射 3 连箭",
                        "✎ 最后一发为光灵箭",
                        "❃ 右键使用",
                        "❃ 20 秒冷却"
                    ).map(Component::text)
                )
                meta.hideFlags()
                item.itemMeta = meta
            }
            item
        }

    override fun executor(): ISkillExecutor =
        ISkillExecutor { context, _ ->
            val player = requireNotNull(context.player)
            val plugin = requireNotNull(context.plugin)
            var shot = 0
            PaperTasks.of(plugin).repeating(
                player,
                step@{ onlinePlayer, task ->
                    if (!onlinePlayer.isOnline || shot >= 3) {
                        task.close()
                        return@step
                    }
                    val direction = onlinePlayer.eyeLocation.direction.normalize()
                    val loc = onlinePlayer.eyeLocation.add(direction.clone().multiply(0.5))
                    val type = if (shot == 2) SpectralArrow::class.java else Arrow::class.java
                    val arrow = onlinePlayer.world.spawn(loc, type) {
                        it.shooter = onlinePlayer
                        it.isCritical = false
                        it.pickupStatus = AbstractArrow.PickupStatus.DISALLOWED
                        it.velocity = direction.multiply(2.8)
                        BuiltinDamageAttributionMarker.markEntitySource(
                            it,
                            onlinePlayer,
                            DefaultContentDeathCauses.wolongArrow,
                            id()
                        )
                    }
                    arrow.damage = 0.8
                    shot++
                },
                null,
                1L,
                4L,
            )
        }

}
