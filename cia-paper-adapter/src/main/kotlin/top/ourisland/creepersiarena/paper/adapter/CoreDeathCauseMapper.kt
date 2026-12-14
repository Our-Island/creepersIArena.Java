package top.ourisland.creepersiarena.paper.adapter

import org.bukkit.event.entity.EntityDamageEvent.DamageCause
import top.ourisland.creepersiarena.api.game.death.DeathCauseId
import top.ourisland.creepersiarena.api.game.death.StandardDeathCauses

object CoreDeathCauseMapper {

    @Suppress("DEPRECATION")
    @JvmStatic
    fun fromDamageCause(damageCause: DamageCause?): DeathCauseId =
        when (damageCause) {
            DamageCause.CONTACT ->
                StandardDeathCauses.CONTACT

            DamageCause.VOID ->
                StandardDeathCauses.VOID

            DamageCause.FIRE,
            DamageCause.FIRE_TICK,
            DamageCause.LAVA,
            DamageCause.HOT_FLOOR ->
                StandardDeathCauses.FIRE

            DamageCause.FALL ->
                StandardDeathCauses.FALL

            DamageCause.DROWNING ->
                StandardDeathCauses.DROWNING

            DamageCause.ENTITY_ATTACK,
            DamageCause.ENTITY_SWEEP_ATTACK,
            DamageCause.PROJECTILE,
            DamageCause.ENTITY_EXPLOSION,
            DamageCause.BLOCK_EXPLOSION,
            DamageCause.SONIC_BOOM,
            DamageCause.MAGIC,
            DamageCause.THORNS ->
                StandardDeathCauses.DIRECT_HIT

            else -> StandardDeathCauses.GENERIC
        }

    @JvmStatic
    fun isExplicitEnvironmentalDamage(damageCause: DamageCause?): Boolean =
        fromDamageCause(damageCause) != StandardDeathCauses.DIRECT_HIT

}
