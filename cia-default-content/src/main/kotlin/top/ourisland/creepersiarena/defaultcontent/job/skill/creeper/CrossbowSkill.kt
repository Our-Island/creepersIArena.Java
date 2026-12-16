package top.ourisland.creepersiarena.defaultcontent.job.skill.creeper

import net.kyori.adventure.text.Component
import org.bukkit.*
import org.bukkit.entity.Firework
import org.bukkit.inventory.ItemStack
import org.bukkit.inventory.meta.CrossbowMeta
import org.bukkit.inventory.meta.FireworkMeta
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
import top.ourisland.creepersiarena.defaultcontent.job.utils.hideFlags

@CiaSkillDef(
    id = "cia:creeper/crossbow",
    job = DefaultJobIds.CREEPER_VALUE,
    type = SkillType.ACTIVE,
    slot = 1,
    defaultCooldown = 7
)
class CrossbowSkill : ISkillDefinition {

    override fun triggers(): List<ITrigger> =
        listOf(Triggers.interactRightClick())

    override fun icon(): ISkillIcon =
        ISkillIcon {
            val crossbow = ItemStack(Material.CROSSBOW)
            val rocket = buildRocket()
            val meta = crossbow.itemMeta
            if (meta is CrossbowMeta) {
                meta.isUnbreakable = true
                meta.setChargedProjectiles(listOf(rocket))
                meta.displayName(Component.text("远程轰炸"))
                meta.lore(
                    listOf("✎ 发射一枚强力烟花弹", "❃ 右键使用", "❃ 7 秒冷却")
                            .map(Component::text),
                )
                meta.hideFlags()
                crossbow.itemMeta = meta
            }
            crossbow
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
        val speed = positive(
            config.getDouble(
                id(),
                "speed",
                SPEED
            ),
            "speed"
        )
        val world = player.world
        val direction = player.eyeLocation.direction.normalize()
        val spawnPosition = player.eyeLocation.add(direction.clone().multiply(0.6))
        world.spawn(
            spawnPosition,
            Firework::class.java,
        ) {
            it.shooter = player
            BuiltinDamageAttributionMarker.markEntitySource(
                it,
                player,
                DefaultContentDeathCauses.creeperFireworkCrossbow,
                id(),
            )
            val meta = it.fireworkMeta
            meta.clearEffects()
            meta.addEffect(buildEffect())
            meta.power = flight
            it.fireworkMeta = meta
            it.velocity = direction.multiply(speed)
            try {
                it.isShotAtAngle = true
            } catch (failure: Exception) {
                context.plugin?.slF4JLogger?.debug(
                    "Could not set firework launch angle",
                    failure
                )
            }
        }
        player.playSound(
            player,
            Sound.ITEM_CROSSBOW_SHOOT,
            SoundCategory.PLAYERS,
            1.0f,
            1.0f,
        )
        player.swingMainHand()
    }

    companion object {

        private const val FLIGHT = 3

        private const val SPEED = 1.9

        private fun buildRocket(): ItemStack {
            val rocket = ItemStack(Material.FIREWORK_ROCKET)
            val meta = rocket.itemMeta
            if (meta is FireworkMeta) {
                meta.clearEffects()
                meta.addEffect(buildEffect())
                meta.power = FLIGHT
                rocket.itemMeta = meta
            }
            return rocket
        }

        private fun buildEffect(): FireworkEffect {
            return FireworkEffect.builder().with(FireworkEffect.Type.CREEPER).withColor(
                Color.fromRGB(3724032),
                Color.fromRGB(1457973),
                Color.fromRGB(1990460),
            ).withFade(
                Color.fromRGB(9029490),
                Color.fromRGB(6649971),
                Color.fromRGB(5861989),
            ).trail(false).flicker(false).build()
        }

        private fun nonNegative(value: Int, key: String): Int {
            if (value >= 0) return value
            throw IllegalArgumentException("${idPath(key)} must be >= 0, got $value")
        }

        private fun positive(value: Double, key: String): Double {
            if (value.isFinite() && value > 0.0) return value
            throw IllegalArgumentException(
                "${idPath(key)} must be a finite positive number, got $value",
            )
        }

        private fun idPath(key: String): String =
            "skills.${CiaConfigPaths.section(DefaultSkillIds.CREEPER_CROSSBOW)}.$key"

    }

}
