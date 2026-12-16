package top.ourisland.creepersiarena.defaultcontent.job.skill.creeper

import org.bukkit.Material
import org.bukkit.entity.Creeper
import org.bukkit.entity.EntityType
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
    id = "cia:creeper/creeper",
    job = DefaultJobIds.CREEPER_VALUE,
    type = SkillType.ACTIVE,
    slot = 0,
    defaultCooldown = 7
)
class CreeperSkill : ISkillDefinition {

    override fun triggers(): List<ITrigger> =
        listOf(Triggers.interactRightClick())

    override fun icon(): ISkillIcon =
        ISkillIcon {
            skillItem(
                Material.REDSTONE_TORCH,
                "苦力怕召唤",
                listOf(
                    "✎ 投掷一只苦力怕",
                    "✎ 立即爆炸，造成爆炸伤害",
                    "❃ 右键使用",
                    "❃ 7 秒冷却"
                ),
            )
        }

    override fun executor(): ISkillExecutor =
        ISkillExecutor { context, _ ->
            val caster = requireNotNull(context.player)
            val world = caster.world
            val config = requireNotNull(context.skillConfig)
            val fuseTicks = positive(
                config.getLong(
                    id(),
                    "fuse-ticks",
                    FUSE_TICKS
                ),
                "fuse-ticks",
            )
            val speed = positive(
                config.getDouble(
                    id(),
                    "speed",
                    SPEED
                ), "speed"
            )
            val explosionPower = finiteFloat(
                positive(
                    config.getDouble(
                        id(),
                        "explosion-power",
                        2.0
                    ),
                    "explosion-power",
                ),
                "explosion-power",
            )
            val direction = caster.location.direction.normalize()
            val spawnLoc = caster.location
                    .add(direction.clone().multiply(1.2))
                    .add(0.0, 0.2, 0.0)
            val creeper = (world.spawnEntity(spawnLoc, EntityType.CREEPER) as Creeper)
            creeper.addScoreboardTag(TAG)
            BuiltinDamageAttributionMarker.markEntitySource(
                creeper,
                caster,
                DefaultContentDeathCauses.creeperExplosionEnemy,
                id(),
            )
            creeper.isInvulnerable = true
            creeper.isCollidable = false
            creeper.velocity = direction.multiply(speed)
            val plugin = requireNotNull(context.plugin)
            PaperTasks.of(plugin).later(
                creeper,
                step@{ ownedCreeper, _ ->
                    if (!ownedCreeper.isValid || ownedCreeper.isDead) return@step
                    world.createExplosion(
                        ownedCreeper.location,
                        explosionPower,
                        false,
                        false,
                        ownedCreeper,
                    )
                    ownedCreeper.remove()
                },
                null,
                fuseTicks,
            )
        }

    companion object {

        private const val FUSE_TICKS = 20L

        private const val SPEED = 1.75

        private const val TAG = "cia_skill_creeper_boom"

        private fun positive(value: Long, key: String): Long {
            if (value > 0L) return value
            throw IllegalArgumentException(idPath(key) + " must be positive, got " + value)
        }

        private fun positive(value: Double, key: String): Double {
            if (value.isFinite() && value > 0.0) return value
            throw IllegalArgumentException(
                idPath(key) + " must be a finite positive number, got " + value,
            )
        }

        private fun finiteFloat(value: Double, key: String): Float {
            if (value <= Float.MAX_VALUE) return value.toFloat()
            throw IllegalArgumentException(
                "${idPath(key)} exceeds the supported float range: $value",
            )
        }

        private fun idPath(key: String): String =
            "skills.${CiaConfigPaths.section(DefaultSkillIds.CREEPER_CREEPER)}.$key"

    }

}
