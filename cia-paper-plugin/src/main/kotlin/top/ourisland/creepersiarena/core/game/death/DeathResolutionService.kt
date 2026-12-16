package top.ourisland.creepersiarena.core.game.death

import org.bukkit.entity.EvokerFangs
import org.bukkit.entity.Player
import org.bukkit.entity.Projectile
import org.bukkit.event.entity.EntityDamageByEntityEvent
import org.bukkit.event.entity.EntityDamageEvent
import org.bukkit.event.entity.PlayerDeathEvent
import org.slf4j.Logger
import top.ourisland.creepersiarena.api.game.death.*
import top.ourisland.creepersiarena.core.identity.NamespaceRegistry
import top.ourisland.creepersiarena.game.api.GameModeId
import top.ourisland.creepersiarena.game.api.Participation
import top.ourisland.creepersiarena.game.runtime.player.CombatRules
import top.ourisland.creepersiarena.paper.adapter.CombatResolver
import top.ourisland.creepersiarena.paper.adapter.CoreDeathCauseMapper
import java.util.*
import kotlin.jvm.optionals.getOrNull

class DeathResolutionService(
    private val log: Logger,
    private val registry: DeathResolutionRegistry,
    private val attributions: DamageAttributionStore,
    private val cleanup: DeathCleanupService,
    private val stats: DeathStatsService,
    private val messages: DeathMessageService,
    private val namespaces: NamespaceRegistry,
) : CombatResolver {

    override fun damage(
        event: EntityDamageEvent,
        victim: Player,
        token: Participation,
    ): DeathAttribution {
        val hit = resolve(event, victim) ?: fallback(event, victim)
        attributions.recordDamage(token, hit)
        return hit
    }

    override fun cause(event: PlayerDeathEvent, token: Participation): DeathCauseId =
        resolveCause(event, event.entity, attributions.take(token))

    override fun clear(token: Participation) {
        attributions.take(token)
    }

    private fun resolve(event: EntityDamageEvent, victim: Player): DeathAttribution? {
        registry.resolvers().forEach {
            try {
                val hit = it.value.resolveDamage(event, victim).getOrNull() ?: return@forEach
                namespaces.requireOwnership(it.owner, hit.causeId.namespace())
                return hit
            } catch (failure: Throwable) {
                log.warn(
                    "[Death] cause resolver failed on damage: owner={} player={} err={}",
                    it.owner,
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

    fun finish(
        result: DeathResult,
        mode: GameModeId?,
        audience: Set<UUID>
    ) {
        val victim = result.victim
        val killer = result.killer
        ArenaPlayerDeathResolvingEvent(victim, killer, result).callEvent()
        cleanup.cleanupAfterDeath(victim)
        stats.record(mode, result)
        messages.broadcast(audience, result)
        ArenaPlayerDeathResolvedEvent(victim, killer, result).callEvent()
        log.debug("[Flow] player death observed: name={}", victim.name)
    }

    private fun resolveCause(
        event: PlayerDeathEvent,
        victim: Player,
        recent: DeathAttribution?,
    ): DeathCauseId {
        registry.resolvers().forEach {
            try {
                val cause = it.value.resolveDeath(
                    event,
                    victim,
                    recent
                ).getOrNull() ?: return@forEach
                namespaces.requireOwnership(it.owner, cause.namespace())
                return cause
            } catch (failure: Throwable) {
                log.warn(
                    "[Death] cause resolver failed on death: owner={} player={} err={}",
                    it.owner,
                    victim.name,
                    failure.message,
                    failure,
                )
            }
        }

        val cause = victim.lastDamageCause?.let { CoreDeathCauseMapper.fromDamageCause(it.cause) }
        return CombatRules.cause(cause, recent?.causeId)
    }

}
