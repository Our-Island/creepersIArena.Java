package top.ourisland.creepersiarena.defaultcontent.job.skill.moison

import org.bukkit.Material
import org.bukkit.Sound
import org.bukkit.SoundCategory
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
    id = "cia:moison/blowgun",
    job = DefaultJobIds.MOISON_VALUE,
    type = SkillType.ACTIVE,
    slot = 0,
    defaultCooldown = 2
)
class BlowgunSkill : ISkillDefinition {

    override fun triggers(): List<ITrigger> =
        listOf(Triggers.interactRightClick())

    override fun icon(): ISkillIcon =
        ISkillIcon {
            skillItem(
                Material.DISPENSER,
                "吹箭机",
                listOf(
                    "✎ 发射一支箭矢",
                    "✎ 命中减少技能 1 / 2 冷却 2 秒",
                    "❃ 右键使用",
                    "❃ 2 秒冷却",
                ),
            )
        }

    override fun executor(): ISkillExecutor =
        ISkillExecutor { context, store ->
            val player = requireNotNull(context.player)
            val spectral = MoisonProjectileSupport.consumeSpectralReserve(
                store,
                player,
                context.nowTick
            )
            val direction = player.eyeLocation.direction.normalize()
            MoisonProjectileSupport.shoot(
                player,
                id(),
                spectral,
                direction,
                2.6,
                1.2
            )
            player.playSound(
                player,
                Sound.BLOCK_DISPENSER_DISPENSE,
                SoundCategory.PLAYERS,
                1f,
                1.25f,
            )
        }

}
