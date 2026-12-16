package top.ourisland.creepersiarena.defaultcontent.job.skill.ysahan

import org.bukkit.Material
import org.bukkit.Particle
import org.bukkit.attribute.Attribute
import org.bukkit.entity.Player
import org.bukkit.persistence.PersistentDataType
import org.bukkit.potion.PotionEffectType
import org.bukkit.util.Vector
import top.ourisland.creepersiarena.api.annotation.CiaSkillDef
import top.ourisland.creepersiarena.api.skill.ISkillExecutor
import top.ourisland.creepersiarena.api.skill.ISkillIcon
import top.ourisland.creepersiarena.api.skill.SkillType
import top.ourisland.creepersiarena.api.skill.event.Triggers
import top.ourisland.creepersiarena.defaultcontent.DefaultJobIds
import top.ourisland.creepersiarena.defaultcontent.game.death.DefaultContentDeathCauses
import top.ourisland.creepersiarena.defaultcontent.job.utils.CombatSkill
import top.ourisland.creepersiarena.defaultcontent.job.utils.builtinKey
import top.ourisland.creepersiarena.defaultcontent.job.utils.skillItem
import top.ourisland.creepersiarena.paper.api.AttributeUtils
import top.ourisland.creepersiarena.paper.api.EntityStateUtils
import top.ourisland.creepersiarena.paper.api.PaperTasks
import kotlin.math.PI
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

@CiaSkillDef(
    id = "cia:ysahan/whale",
    job = DefaultJobIds.YSAHAN_VALUE,
    type = SkillType.ACTIVE,
    slot = 2,
    defaultCooldown = 26
)
internal class WhaleSkill : CombatSkill() {

    override fun triggers() =
        listOf(Triggers.interactRightClick())

    override fun icon() =
        ISkillIcon {
            skillItem(
                Material.PUFFERFISH,
                "我是一个鲸鱼！",
                listOf(
                    "✎ 进入强化形态并投下河豚炸弹",
                    "✎ 击杀可延长持续时间",
                    "❃ 右键使用",
                    "❃ 26 秒冷却"
                ),
            )
        }

    override fun executor() =
        ISkillExecutor { context, _ ->
            val player = requireNotNull(context.player)
            EntityStateUtils.markTimed(
                player.persistentDataContainer,
                builtinKey("ysahan_whale_until"),
                8000L,
            )
            val tasks = PaperTasks.of(requireNotNull(context.plugin))
            startLoop(player, tasks)
            repeat(10) {
                val angle = Random.nextDouble(0.0, PI * 2)
                val dist = Random.nextDouble(1.5, 5.0)
                val delay = Random.nextLong(20L, 50L)
                val offset = Vector(cos(angle) * dist, 0.0, sin(angle) * dist)
                tasks.later(
                    player,
                    step@{ onlinePlayer, _ ->
                        if (!onlinePlayer.isOnline) return@step
                        val center = onlinePlayer.location.add(offset)
                        center.world.spawnParticle(
                            Particle.EXPLOSION,
                            center,
                            1,
                            0.0,
                            0.0,
                            0.0,
                            0.0
                        )
                        nearbyOtherPlayers(onlinePlayer, 6.0).forEach { target ->
                            val distance = target.location.distance(center)
                            if (distance > 5.0) return@forEach
                            val damage = when (distance.toInt()) {
                                0, 1 -> 6.0
                                2 -> 5.5
                                3 -> 5.0
                                4 -> 4.0
                                else -> 3.0
                            }
                            damage(
                                onlinePlayer,
                                target,
                                damage,
                                DefaultContentDeathCauses.ysahanFishExplosion,
                            )
                            glow(
                                target,
                                maxOf(20.0, (5.5 - distance) * 20).toInt()
                            )
                        }
                    },
                    null,
                    delay,
                )
            }
        }

    private fun startLoop(player: Player, tasks: PaperTasks) {
        if (player.persistentDataContainer.has(
                builtinKey("ysahan_whale_task"),
                PersistentDataType.BYTE,
            )
        ) return
        player.persistentDataContainer.set(
            builtinKey("ysahan_whale_task"),
            PersistentDataType.BYTE,
            1.toByte(),
        )
        tasks.repeating(
            player,
            step@{ onlinePlayer, task ->
                val until = EntityStateUtils.timedUntil(
                    onlinePlayer.persistentDataContainer,
                    builtinKey("ysahan_whale_until"),
                )
                val now = System.currentTimeMillis()
                if (!onlinePlayer.isOnline || until == null || until <= now) {
                    EntityStateUtils.clearTimed(
                        onlinePlayer.persistentDataContainer,
                        builtinKey("ysahan_whale_until"),
                    )
                    onlinePlayer.persistentDataContainer.remove(builtinKey("ysahan_whale_task"))
                    onlinePlayer.exp = 0f
                    onlinePlayer.level = 0
                    AttributeUtils.setBaseValue(onlinePlayer, 1.0, Attribute.SCALE)
                    task.close()
                    return@step
                }
                boosts.forEach {
                    EntityStateUtils.applyHiddenEffect(onlinePlayer, it, 15)
                }
                onlinePlayer.exp = ((until - now) / 8000.0).coerceIn(0.0, 1.0).toFloat()
                onlinePlayer.level = ceil((until - now) / 1000.0).toInt()
                AttributeUtils.setBaseValue(onlinePlayer, 1.3, Attribute.SCALE)
            },
            null,
            1L,
            5L,
        )
    }

    private val boosts by lazy {
        listOf(
            PotionEffectType.SPEED,
            PotionEffectType.JUMP_BOOST,
            PotionEffectType.STRENGTH,
            PotionEffectType.RESISTANCE
        )
    }

}
