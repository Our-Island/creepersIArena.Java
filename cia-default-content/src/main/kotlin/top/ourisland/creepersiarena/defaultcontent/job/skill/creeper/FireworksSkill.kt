package top.ourisland.creepersiarena.defaultcontent.job.skill.creeper

import org.bukkit.Color
import org.bukkit.FireworkEffect
import org.bukkit.Material
import org.bukkit.entity.Firework
import org.bukkit.potion.PotionEffect
import org.bukkit.potion.PotionEffectType
import top.ourisland.creepersiarena.api.annotation.CiaSkillDef
import top.ourisland.creepersiarena.api.identity.CiaConfigPaths
import top.ourisland.creepersiarena.api.skill.ISkillDefinition
import top.ourisland.creepersiarena.api.skill.ISkillExecutor
import top.ourisland.creepersiarena.api.skill.ISkillIcon
import top.ourisland.creepersiarena.api.skill.SkillType
import top.ourisland.creepersiarena.api.skill.event.ITrigger
import top.ourisland.creepersiarena.api.skill.event.Triggers
import top.ourisland.creepersiarena.defaultcontent.DefaultJobIds
import top.ourisland.creepersiarena.defaultcontent.DefaultSkillIds
import top.ourisland.creepersiarena.defaultcontent.game.death.BuiltinDamageAttributionMarker
import top.ourisland.creepersiarena.defaultcontent.game.death.DefaultContentDeathCauses
import top.ourisland.creepersiarena.defaultcontent.job.utils.skillItem
import top.ourisland.creepersiarena.paper.api.PaperTasks

@CiaSkillDef(
    id = "cia:creeper/fireworks",
    job = DefaultJobIds.CREEPER_VALUE,
    type = SkillType.ACTIVE,
    slot = 2,
    defaultCooldown = 20
)
class FireworksSkill : ISkillDefinition {

    override fun triggers(): List<ITrigger> =
        listOf(Triggers.interactRightClick())

    override fun icon(): ISkillIcon =
        ISkillIcon {
            skillItem(
                Material.COMPARATOR,
                "烟花坐骑",
                listOf("✎ 骑乘烟花进行机动位移", "❃ 右键使用", "❃ 20 秒冷却"),
            )
        }

    override fun executor(): ISkillExecutor = ISkillExecutor { context, _ ->
        val player = requireNotNull(context.player)
        val config = requireNotNull(context.skillConfig)
        val flight = nonNegative(
            config.getInt(
                id(),
                "flight",
                FLIGHT
            ),
            "flight"
        )
        val rideTicks = positive(
            config.getInt(
                id(),
                "ride-ticks",
                RIDE_TICKS
            ),
            "ride-ticks",
        )
        val forward = config.getDouble(
            id(),
            "forward",
            FORWARD
        )
        val up = config.getDouble(
            id(),
            "up",
            UP
        )
        val slowFallingTicks = nonNegative(
            config.getInt(
                id(),
                "slow-falling-ticks",
                20
            ),
            "slow-falling-ticks",
        )
        val spawnForward = config.getDouble(
            id(),
            "spawn-forward",
            0.8
        )
        val spawnUp = config.getDouble(
            id(),
            "spawn-up",
            0.2
        )
        player.addPotionEffect(
            PotionEffect(
                PotionEffectType.SLOW_FALLING,
                slowFallingTicks,
                0,
                true,
                false,
                false,
            ),
        )
        val world = player.world
        val direction = player.location.direction.normalize()
        val spawn = player.location
                .add(direction.clone().multiply(spawnForward))
                .add(0.0, spawnUp, 0.0)
        val fw = world.spawn(
            spawn,
            Firework::class.java,
        ) {
            val m = it.fireworkMeta
            m.clearEffects()
            m.addEffect(buildEffect())
            m.power = flight
            it.fireworkMeta = m
            it.addScoreboardTag(TAG_SKILL3_FW)
            it.addScoreboardTag(TAG_SKILL3_OWNER + player.uniqueId)
            BuiltinDamageAttributionMarker.markEntitySource(
                it,
                player,
                DefaultContentDeathCauses.creeperFireworkMount,
                id(),
            )
            try {
                it.isShotAtAngle = true
            } catch (failure: Exception) {
                context.plugin?.slF4JLogger?.debug(
                    "Could not set firework launch angle",
                    failure
                )
            }
        }
        fw.addPassenger(player)
        val plugin = requireNotNull(context.plugin)
        var t = 0
        PaperTasks.of(plugin).repeating(
            fw,
            step@{ ownedFw, task ->
                if (!ownedFw.isValid || ownedFw.isDead) {
                    task.close()
                    return@step
                }
                val velocity = direction.clone().multiply(forward)
                velocity.setY(up)
                ownedFw.velocity = velocity
                t++
                if (t >= rideTicks) {
                    task.close()
                    if (player.isInsideVehicle) player.leaveVehicle()
                    if (ownedFw.isValid && !ownedFw.isDead) ownedFw.detonate()
                    ownedFw.remove()
                }
            },
            null,
            1L,
            1L,
        )
    }

    companion object {

        const val TAG_SKILL3_FW: String = "cia_skill3_fw"

        const val TAG_SKILL3_OWNER: String = "cia_skill3_owner:"

        private const val FLIGHT = 1

        private const val RIDE_TICKS = 20

        private const val FORWARD = 0.84

        private const val UP = 0.6

        private fun nonNegative(value: Int, key: String): Int {
            if (value >= 0) return value
            throw IllegalArgumentException("${idPath(key)} must be >= 0, got $value")
        }

        private fun positive(value: Int, key: String): Int {
            if (value > 0) return value
            throw IllegalArgumentException("${idPath(key)} must be positive, got $value")
        }

        private fun buildEffect(): FireworkEffect {
            return FireworkEffect.builder().with(FireworkEffect.Type.CREEPER).withColor(
                Color.fromRGB(14221236),
                Color.fromRGB(9568176),
                Color.fromRGB(8454097),
            ).withFade(
                Color.fromRGB(6721280),
                Color.fromRGB(39445),
                Color.fromRGB(35668),
            ).trail(false).flicker(false).build()
        }

        private fun idPath(key: String): String =
            "skills.${CiaConfigPaths.section(DefaultSkillIds.CREEPER_FIREWORKS)}.$key"

    }

}
