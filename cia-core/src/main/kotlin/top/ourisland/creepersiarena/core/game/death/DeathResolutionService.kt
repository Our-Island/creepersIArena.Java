package top.ourisland.creepersiarena.core.game.death

import org.bukkit.Bukkit
import org.bukkit.entity.Player
import org.bukkit.event.entity.PlayerDeathEvent
import org.slf4j.Logger
import top.ourisland.creepersiarena.api.ability.CoreAbilities
import top.ourisland.creepersiarena.api.ability.IAbilityGate
import top.ourisland.creepersiarena.api.game.death.*
import top.ourisland.creepersiarena.api.game.player.PlayerSessionStore
import top.ourisland.creepersiarena.api.game.player.PlayerState
import top.ourisland.creepersiarena.core.identity.NamespaceRegistry
import top.ourisland.creepersiarena.game.runtime.player.CombatRules
import top.ourisland.creepersiarena.paper.adapter.CoreDeathCauseMapper
import kotlin.jvm.optionals.getOrNull

class DeathResolutionService(
    private val log: Logger,
    private val store: PlayerSessionStore,
    private val registry: DeathResolutionRegistry,
    private val attributions: DamageAttributionStore,
    private val cleanup: DeathCleanupService,
    private val stats: DeathStatsService,
    private val streaks: DeathStreakService,
    private val messages: DeathMessageService,
    private val abilities: IAbilityGate,
    private val namespaces: NamespaceRegistry,
) {

    fun handleDeath(event: PlayerDeathEvent) {
        val victim = event.entity
        if (store.get(victim)?.state() != PlayerState.IN_GAME) return

        event.drops.clear()
        event.droppedExp = 0
        event.deathMessage(null)

        val tick = attributions.currentTick()
        val recent = attributions.findRecent(victim.uniqueId, tick).getOrNull()
        val cause = resolveCause(event, victim, recent)
        val killer = resolveKiller(victim, recent)
        val streak =
            if (abilities.isEnabled(
                    CoreAbilities.KILL_STREAK,
                    victim,
                    "death_resolution"
                )
            ) {
                streaks.apply(victim, killer, tick)
            } else {
                val label = when (killer) {
                    null -> DeathMessageLabel.SUICIDE
                    else -> DeathMessageLabel.KILL
                }
                DeathStreakService.StreakOutcome(0, 0, label)
            }
        val result = DeathResult(
            victim,
            killer,
            cause,
            killer == null,
            killer != null,
            streak.killerStreakAfterKill,
            streak.victimStreakBeforeDeath,
            streak.label,
        )

        ArenaPlayerDeathResolvingEvent(victim, killer, result).callEvent()
        cleanup.cleanupAfterDeath(victim)
        stats.record(result)
        messages.broadcast(result)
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
                val cause = it.value().resolveDeath(
                    event,
                    victim,
                    recent
                ).getOrNull() ?: return@forEach
                namespaces.requireOwnership(it.owner(), cause.namespace())
                return cause
            } catch (failure: Throwable) {
                log.warn(
                    "[Death] cause resolver failed on death: owner={} player={} err={}",
                    it.owner(),
                    victim.name,
                    failure.message,
                    failure,
                )
            }
        }

        val cause = victim.lastDamageCause?.let { CoreDeathCauseMapper.fromDamageCause(it.cause) }
        return CombatRules.cause(cause, recent?.causeId())
    }

    private fun resolveKiller(victim: Player, recent: DeathAttribution?): Player? {
        if (recent?.selfInflicted() == true)
            return null
        recent?.attackerId()?.let { attacker ->
            if (attacker == victim.uniqueId)
                return null
            Bukkit.getPlayer(attacker)
                    ?.takeIf { it.isOnline }
                    ?.let { return it }
        }
        return victim.killer?.takeUnless { it.uniqueId == victim.uniqueId }
    }

}
