package top.ourisland.creepersiarena.api.game.death

import org.bukkit.event.entity.EntityDamageEvent
import top.ourisland.creepersiarena.api.skill.SkillId
import java.util.*

@JvmRecord
data class DeathAttribution(
    val causeId: DeathCauseId,
    val attackerId: UUID?,
    val victimId: UUID?,
    val selfInflicted: Boolean,
    val friendlyFire: Boolean,
    val sourceSkillId: SkillId?,
    val bukkitCause: EntityDamageEvent.DamageCause,
    val tick: Long
)
