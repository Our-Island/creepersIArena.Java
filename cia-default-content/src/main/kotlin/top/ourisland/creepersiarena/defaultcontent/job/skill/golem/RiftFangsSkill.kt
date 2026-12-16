package top.ourisland.creepersiarena.defaultcontent.job.skill.golem

import org.bukkit.Bukkit
import org.bukkit.Material
import org.bukkit.Sound
import org.bukkit.SoundCategory
import org.bukkit.entity.EvokerFangs
import org.bukkit.persistence.PersistentDataType
import org.bukkit.potion.PotionEffect
import org.bukkit.potion.PotionEffectType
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
import top.ourisland.creepersiarena.defaultcontent.game.death.DefaultContentDeathCauses
import top.ourisland.creepersiarena.defaultcontent.job.utils.builtinKey
import top.ourisland.creepersiarena.defaultcontent.job.utils.skillItem
import java.util.*

@CiaSkillDef(
    id = "cia:golem/rift_fangs",
    job = DefaultJobIds.GOLEM_VALUE,
    type = SkillType.ACTIVE,
    slot = 2,
    defaultCooldown = 20
)
class RiftFangsSkill : ISkillDefinition {

    override fun triggers(): List<ITrigger> =
        listOf(Triggers.interactRightClick())

    override fun icon(): ISkillIcon =
        ISkillIcon {
            skillItem(
                Material.SCULK_SHRIEKER,
                "裂隙石牙",
                listOf(
                    "✎ 对最近命中的目标释放石牙",
                    "✎ 需要目标仍在 15 格内",
                    "❃ 右键使用",
                    "❃ 20 秒冷却",
                ),
            )
        }

    override fun executor(): ISkillExecutor =
        ISkillExecutor { context, _ ->
            val player = requireNotNull(context.player)
            val raw = player.persistentDataContainer.get(
                builtinKey("golem_last_target"),
                PersistentDataType.STRING,
            )
            val target = try {
                raw?.let { Bukkit.getPlayer(UUID.fromString(it)) }
            } catch (_: IllegalArgumentException) {
                null
            }
            if (target == null
                || !target.isOnline
                || target.world !== player.world
                || target.location.distanceSquared(player.location) > 225
            ) {
                player.playSound(
                    player,
                    Sound.BLOCK_NOTE_BLOCK_BASS,
                    SoundCategory.PLAYERS,
                    1f,
                    0.75f,
                )
                throw SkillActivationRejectedException.reject()
            }
            target.addPotionEffect(
                PotionEffect(
                    PotionEffectType.SLOWNESS,
                    30,
                    6,
                    true,
                    false,
                    false
                ),
            )
            target.addPotionEffect(
                PotionEffect(
                    PotionEffectType.JUMP_BOOST,
                    30,
                    128,
                    true,
                    false,
                    false,
                ),
            )
            player.world.spawn(
                target.location,
                EvokerFangs::class.java,
                { fangs ->
                    try {
                        fangs.owner = player
                    } catch (failure: Exception) {
                        context.plugin?.slF4JLogger?.debug(
                            "Could not set evoker fangs owner",
                            failure
                        )
                    }
                    BuiltinDamageAttributionMarker.markEntitySource(
                        fangs,
                        player,
                        DefaultContentDeathCauses.golemFangs,
                        id()
                    )
                },
            )
            player.playSound(
                player,
                Sound.ENTITY_EVOKER_CAST_SPELL,
                SoundCategory.PLAYERS,
                1f,
                0.8f,
            )
        }

}
