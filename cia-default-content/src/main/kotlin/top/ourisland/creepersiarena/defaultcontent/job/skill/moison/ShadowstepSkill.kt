package top.ourisland.creepersiarena.defaultcontent.job.skill.moison

import org.bukkit.Material
import org.bukkit.Particle
import org.bukkit.Sound
import org.bukkit.SoundCategory
import org.bukkit.entity.AbstractArrow
import org.bukkit.persistence.PersistentDataType
import top.ourisland.creepersiarena.api.annotation.CiaSkillDef
import top.ourisland.creepersiarena.api.skill.ISkillDefinition
import top.ourisland.creepersiarena.api.skill.ISkillExecutor
import top.ourisland.creepersiarena.api.skill.ISkillIcon
import top.ourisland.creepersiarena.api.skill.SkillType
import top.ourisland.creepersiarena.api.skill.event.ITrigger
import top.ourisland.creepersiarena.api.skill.event.Triggers
import top.ourisland.creepersiarena.api.skill.runtime.SkillActivationRejectedException
import top.ourisland.creepersiarena.defaultcontent.DefaultJobIds
import top.ourisland.creepersiarena.defaultcontent.game.death.BuiltinDamageAttributionMarker
import top.ourisland.creepersiarena.defaultcontent.job.utils.builtinKey
import top.ourisland.creepersiarena.defaultcontent.job.utils.skillItem

@CiaSkillDef(
    id = "cia:moison/shadowstep",
    job = DefaultJobIds.MOISON_VALUE,
    type = SkillType.ACTIVE,
    slot = 2,
    defaultCooldown = 20
)
class ShadowstepSkill : ISkillDefinition {

    override fun triggers(): List<ITrigger> =
        listOf(Triggers.interactRightClick())

    override fun icon(): ISkillIcon =
        ISkillIcon {
            skillItem(
                Material.ENDER_EYE,
                "光影传送",
                listOf(
                    "✎ 传送到最近的光灵箭位置",
                    "❃ 右键使用",
                    "❃ 20 秒冷却"
                ),
            )
        }

    override fun executor(): ISkillExecutor =
        ISkillExecutor { context, _ ->
            val player = requireNotNull(context.player)
            val owner = player.uniqueId
            val target = player.world.entities.asSequence()
                    .filterIsInstance<AbstractArrow>()
                    .filter { BuiltinDamageAttributionMarker.readEntitySource(it)?.ownerId == owner }
                    .filter {
                        it.persistentDataContainer.has(
                            builtinKey("moison_spectral"),
                            PersistentDataType.BYTE
                        )
                    }
                    .filter { it.location.distanceSquared(player.location) <= 40 * 40 }
                    .minByOrNull { it.location.distanceSquared(player.location) }
            if (target == null) {
                player.playSound(
                    player,
                    Sound.BLOCK_NOTE_BLOCK_BASS,
                    SoundCategory.PLAYERS,
                    1f,
                    0.8f,
                )
                throw SkillActivationRejectedException.reject()
            }
            val loc = target.location.clone().add(0.0, 0.15, 0.0)
            player.world.spawnParticle(
                Particle.REVERSE_PORTAL,
                player.location.add(0.0, 1.0, 0.0),
                32,
                0.3,
                0.3,
                0.3,
                0.02,
            )
            player.teleport(loc)
            player.world.spawnParticle(
                Particle.END_ROD,
                loc.clone().add(0.0, 1.0, 0.0),
                32,
                0.25,
                0.25,
                0.25,
                0.01,
            )
            player.playSound(
                player,
                Sound.ENTITY_ENDERMAN_TELEPORT,
                SoundCategory.PLAYERS,
                1f,
                1.2f,
            )
        }

}
