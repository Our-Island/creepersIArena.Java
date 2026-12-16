package top.ourisland.creepersiarena.defaultcontent.game.death

import org.bukkit.Bukkit
import org.bukkit.entity.EvokerFangs
import org.bukkit.entity.Firework
import org.bukkit.entity.Player
import org.bukkit.entity.Projectile
import org.bukkit.event.entity.EntityDamageByEntityEvent
import org.bukkit.event.entity.EntityDamageEvent
import org.bukkit.event.entity.PlayerDeathEvent
import top.ourisland.creepersiarena.api.game.death.DeathAttribution
import top.ourisland.creepersiarena.api.game.death.DeathCauseId
import top.ourisland.creepersiarena.api.game.death.IDeathCauseResolver
import top.ourisland.creepersiarena.api.job.JobId
import top.ourisland.creepersiarena.api.skill.SkillId
import top.ourisland.creepersiarena.defaultcontent.DefaultContentIds
import top.ourisland.creepersiarena.defaultcontent.DefaultJobIds
import top.ourisland.creepersiarena.defaultcontent.DefaultSkillIds
import top.ourisland.creepersiarena.game.api.PlayerState
import top.ourisland.creepersiarena.game.api.player.ActiveRoster
import java.util.*

internal class BuiltinDeathCauseResolver(
    private val sessions: ActiveRoster,
    private val currentTick: () -> Long,
) : IDeathCauseResolver {

    private val skillPrefixes = DefaultJobIds.all.map { "skill/${it.path()}/" }

    override fun resolveDamage(
        event: EntityDamageEvent,
        victim: Player
    ): DeathAttribution? {
        val marked = BuiltinDamageAttributionMarker.consumeNextDamage(victim)
        return when {
            marked != null && isDefaultContentCause(marked.causeId) ->
                attribution(
                    marked.causeId,
                    marked.ownerId,
                    victim,
                    marked.sourceSkillId,
                    event.cause
                )

            event is EntityDamageByEntityEvent -> resolveByEntityDamage(event, victim)
            else -> null
        }
    }

    override fun resolveDeath(
        event: PlayerDeathEvent,
        victim: Player,
        lastAttribution: DeathAttribution?,
    ): DeathCauseId? =
        lastAttribution
                ?.takeIf { isDefaultContentCause(it.causeId) }
                ?.let { adjustCauseForVictim(it.causeId, it.attackerId, victim) }

    private fun isDefaultContentCause(causeId: DeathCauseId): Boolean =
        causeId.namespace() == DefaultContentIds.NAMESPACE
                && skillPrefixes.any { causeId.path().startsWith(it) }

    private fun adjustCauseForVictim(
        causeId: DeathCauseId,
        attackerId: UUID?,
        victim: Player
    ): DeathCauseId =
        when {
            !DefaultContentDeathCauses.isCreeperExplosion(causeId) -> causeId
            attackerId == null -> DefaultContentDeathCauses.creeperExplosionEnemy
            attackerId == victim.uniqueId -> DefaultContentDeathCauses.creeperExplosionSelf
            isFriendly(attackerId, victim) -> DefaultContentDeathCauses.creeperExplosionFriendly
            else -> DefaultContentDeathCauses.creeperExplosionEnemy
        }

    private fun isFriendly(attackerId: UUID, victim: Player): Boolean {
        if (Bukkit.getPlayer(attackerId) == null) return false
        val roster = sessions.current() ?: return false
        val attacker = roster.member(attackerId) ?: return false
        val target = roster.member(victim.uniqueId) ?: return false
        return attacker.state == PlayerState.IN_GAME
                && target.state == PlayerState.IN_GAME
                && attacker.team != null
                && attacker.team == target.team
    }

    private fun resolveByEntityDamage(
        event: EntityDamageByEntityEvent,
        victim: Player
    ): DeathAttribution? {
        val damager = event.damager
        if (damager is Player && selectedJobId(damager) == DefaultJobIds.AVENGER) {
            return attribution(
                directAvengerCauseFor(damager),
                damager.uniqueId,
                victim,
                null,
                event.cause
            )
        }

        BuiltinDamageAttributionMarker.readEntitySource(damager)
                ?.takeIf { isDefaultContentCause(it.causeId) }
                ?.let {
                    return attribution(
                        it.causeId,
                        it.ownerId,
                        victim,
                        it.sourceSkillId,
                        event.cause
                    )
                }

        return when (damager) {
            is Firework -> {
                val shooter = damager.shooter as? Player ?: return null
                if (selectedJobId(shooter) != DefaultJobIds.CREEPER) return null
                attribution(
                    DefaultContentDeathCauses.creeperFireworkCrossbow,
                    shooter.uniqueId,
                    victim,
                    null,
                    event.cause
                )
            }

            is Projectile -> {
                val shooter = damager.shooter as? Player ?: return null
                val cause = when (selectedJobId(shooter)) {
                    DefaultJobIds.MOISON -> DefaultContentDeathCauses.moisonArrow1
                    DefaultJobIds.WOLONG -> DefaultContentDeathCauses.wolongArrow
                    else -> return null
                }
                attribution(
                    cause,
                    shooter.uniqueId,
                    victim,
                    null,
                    event.cause
                )
            }

            is EvokerFangs -> {
                val owner = damager.owner as? Player ?: return null
                attribution(
                    DefaultContentDeathCauses.golemFangs,
                    owner.uniqueId,
                    victim,
                    DefaultSkillIds.GOLEM_RIFT_FANGS,
                    event.cause,
                )
            }

            else -> null
        }
    }

    private fun attribution(
        causeId: DeathCauseId,
        attackerId: UUID,
        victim: Player,
        sourceSkillId: SkillId?,
        damageCause: EntityDamageEvent.DamageCause,
    ): DeathAttribution =
        DeathAttribution(
            adjustCauseForVictim(causeId, attackerId, victim),
            attackerId,
            victim.uniqueId,
            attackerId == victim.uniqueId,
            isFriendly(attackerId, victim),
            sourceSkillId,
            damageCause,
            currentTick(),
        )

    private fun directAvengerCauseFor(attacker: Player): DeathCauseId =
        when {
            attacker.health <= 10.0 -> DefaultContentDeathCauses.avengerStrongHit
            else -> DefaultContentDeathCauses.avengerNormalHit
        }

    private fun selectedJobId(player: Player): JobId? =
        sessions.current()?.member(player.uniqueId)?.job

}
