package top.ourisland.creepersiarena.core.game.death

import org.bukkit.entity.EvokerFangs
import org.bukkit.entity.Player
import org.bukkit.entity.Projectile
import org.bukkit.event.EventHandler
import org.bukkit.event.Listener
import org.bukkit.event.entity.EntityDamageByEntityEvent
import org.bukkit.event.entity.EntityDamageEvent
import org.bukkit.event.player.PlayerQuitEvent
import org.slf4j.Logger
import top.ourisland.creepersiarena.api.game.death.DeathAttribution
import top.ourisland.creepersiarena.api.game.death.StandardDeathCauses
import top.ourisland.creepersiarena.api.game.player.PlayerSessionStore
import top.ourisland.creepersiarena.api.game.player.PlayerState
import top.ourisland.creepersiarena.core.identity.NamespaceRegistry
import top.ourisland.creepersiarena.paper.adapter.CoreDeathCauseMapper
import kotlin.jvm.optionals.getOrNull

class ArenaDamageAttributionListener(
    private val log: Logger,
    private val sessions: PlayerSessionStore,
    private val registry: DeathResolutionRegistry,
    private val attributions: DamageAttributionStore,
    private val streaks: DeathStreakService,
    private val namespaces: NamespaceRegistry,
) : Listener {

    @EventHandler(ignoreCancelled = true)
    fun onDamage(event: EntityDamageEvent) {
        val victim = event.entity as? Player ?: return
        if (sessions.get(victim)?.state() != PlayerState.IN_GAME) return
        val hit = resolve(event, victim) ?: fallback(event, victim)
        attributions.recordDamage(victim.uniqueId, hit)
    }

    private fun resolve(event: EntityDamageEvent, victim: Player): DeathAttribution? {
        registry.resolvers().forEach {
            try {
                val hit = it.value().resolveDamage(event, victim).getOrNull() ?: return@forEach
                namespaces.requireOwnership(it.owner(), hit.causeId().namespace())
                return hit
            } catch (failure: Throwable) {
                log.warn(
                    "[Death] cause resolver failed on damage: owner={} player={} err={}",
                    it.owner(),
                    victim.name,
                    failure.message,
                    failure,
                )
            }
        }
        return null
    }

    private fun fallback(event: EntityDamageEvent, victim: Player): DeathAttribution {
        val attacker = when (val source = (event as? EntityDamageByEntityEvent)?.damager) {
            is Player -> source
            is Projectile -> source.shooter as? Player
            is EvokerFangs -> source.owner as? Player
            else -> null
        }
        val mapped = CoreDeathCauseMapper.fromDamageCause(event.cause)
        val cause =
            if (attacker != null && mapped == StandardDeathCauses.GENERIC)
                StandardDeathCauses.DIRECT_HIT
            else
                mapped
        return DeathAttribution(
            cause,
            attacker?.uniqueId,
            victim.uniqueId,
            attacker?.uniqueId == victim.uniqueId,
            false,
            null,
            event.cause,
            attributions.currentTick(),
        )
    }

    @EventHandler
    fun onQuit(event: PlayerQuitEvent) {
        val id = event.player.uniqueId
        attributions.clear(id)
        streaks.clear(id)
    }

}
