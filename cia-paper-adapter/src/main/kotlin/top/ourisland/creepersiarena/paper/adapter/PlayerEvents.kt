package top.ourisland.creepersiarena.paper.adapter

import org.bukkit.Location
import org.bukkit.entity.Player
import org.bukkit.event.EventHandler
import org.bukkit.event.EventPriority
import org.bukkit.event.Listener
import org.bukkit.event.entity.EntityDamageByEntityEvent
import org.bukkit.event.entity.EntityDamageEvent
import org.bukkit.event.entity.PlayerDeathEvent
import org.bukkit.event.player.PlayerMoveEvent
import org.bukkit.event.player.PlayerQuitEvent
import org.bukkit.event.player.PlayerRespawnEvent
import org.bukkit.event.player.PlayerTeleportEvent
import org.slf4j.Logger
import top.ourisland.creepersiarena.api.game.death.DeathAttribution
import top.ourisland.creepersiarena.api.game.death.DeathCauseId
import top.ourisland.creepersiarena.api.game.death.StandardDeathCauses
import top.ourisland.creepersiarena.game.api.*
import top.ourisland.creepersiarena.game.api.player.Member
import top.ourisland.creepersiarena.game.api.player.Point
import top.ourisland.creepersiarena.game.runtime.RunningSession
import top.ourisland.creepersiarena.game.runtime.player.PlayerAction
import top.ourisland.creepersiarena.game.runtime.player.PlayerInput
import top.ourisland.creepersiarena.game.runtime.player.PlayerLifecycleManager
import top.ourisland.creepersiarena.game.runtime.player.RosterSnapshot
import java.util.*

interface CombatResolver {

    fun damage(
        event: EntityDamageEvent,
        victim: Player,
        token: Participation
    ): DeathAttribution

    fun cause(event: PlayerDeathEvent, token: Participation): DeathCauseId

    fun clear(token: Participation)

}

class PlayerEvents(
    private val connections: PlayerLifecycleManager,
    private val active: () -> RunningSession?,
    private val logger: Logger,
    private val resolver: CombatResolver? = null,
) : Listener {

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    fun onMove(event: PlayerMoveEvent) {
        if (event !is PlayerTeleportEvent)
            move(event.player, event.to)
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    fun onTeleport(event: PlayerTeleportEvent) {
        move(event.player, event.to)
    }

    private fun move(player: Player, location: Location) {
        val roster = active()?.snapshot() as? RosterSnapshot<*> ?: return
        val member = roster.member(player.uniqueId) ?: return
        val point = with(location) { Point(world.uid, x, y, z, yaw, pitch) }
        connections.recordPosition(roster.session(), member, point)
    }

    @EventHandler(ignoreCancelled = true)
    fun onDamage(event: EntityDamageEvent) {
        val player = event.entity as? Player
            ?: return

        submit(player) { view, member ->
            val token = requireNotNull(member.participation)
            val hit = resolver?.damage(event, player, token)
            val source = when {
                hit == null ->
                    (event as? EntityDamageByEntityEvent)?.damageSource?.causingEntity?.uniqueId

                hit.selfInflicted ->
                    player.uniqueId

                else -> hit.attackerId
            }
            val attacker = source?.let { view.players()[PlayerId(it)]?.participation }
            val cause = hit?.causeId ?: CoreDeathCauseMapper.fromDamageCause(event.cause)
            PlayerAction.Damage(
                attacker,
                CoreDeathCauseMapper.isExplicitEnvironmentalDamage(event.cause),
                if (hit == null && attacker != null && cause == StandardDeathCauses.GENERIC)
                    StandardDeathCauses.DIRECT_HIT
                else cause,
                hit?.friendlyFire == true,
            )
        }
    }

    @EventHandler
    fun onQuit(event: PlayerQuitEvent) {
        val view = active()?.snapshot() as? RosterSnapshot<*> ?: return
        val member = view.member(event.player.uniqueId) ?: return
        if (!connections.current(member.connection)) return
        resolver?.clear(member.participation ?: return)
    }

    @EventHandler
    fun onDeath(event: PlayerDeathEvent) {
        submit(event.entity) { view, member ->
            event.drops.clear()
            event.droppedExp = 0
            event.deathMessage(null)
            val killer = event.entity.killer?.uniqueId
                    ?.let { view.players()[PlayerId(it)] }
            val cause = resolver?.cause(event, requireNotNull(member.participation))
                ?: event.entity.lastDamageCause?.cause?.let(CoreDeathCauseMapper::fromDamageCause)
            PlayerAction.Death(killer?.participation, cause)
        }
    }

    @EventHandler
    fun onRespawn(event: PlayerRespawnEvent) {
        submit(event.player, respawning = true) { view, member ->
            val plan = view.respawnPlan(member)
            val point = plan.point
            event.respawnLocation = Position(
                point.world,
                point.x, point.y, point.z,
                point.yaw, point.pitch
            ).resolve()
            PlayerAction.RespawnAt(plan)
        }
    }

    private inline fun submit(
        player: Player,
        respawning: Boolean = false,
        action: (RosterSnapshot<*>, Member) -> PlayerAction
    ) {
        val session = active() ?: return
        val roster = session.snapshot() as? RosterSnapshot<*> ?: return
        val member = roster.members[PlayerId(player.uniqueId)] ?: return
        if (!connections.current(member.connection)) return
        val awaitingHub = respawning && member.dead && member.state == PlayerState.HUB
        val playing = member.state == PlayerState.IN_GAME && member.participation != null
        if (!awaitingHub && !playing)
            return

        val command = PlayerInput(member, action(roster, member))
        val input = Envelope(
            CommandId(UUID.randomUUID()),
            roster.session(),
            roster.revision(),
            roster.phase(),
            member.participation,
            command
        )
        session.submit(input).whenComplete { receipt, failure ->
            when {
                failure != null ->
                    logger.error(
                        "Player event failed for {}",
                        input.id,
                        failure
                    )

                receipt.outcome != Outcome.ACCEPTED
                        && receipt.outcome != Outcome.STALE
                        && receipt.outcome != Outcome.CLOSED ->
                    logger.warn(
                        "Player event {} returned {}",
                        input.id,
                        receipt.outcome
                    )
            }
        }
    }

}
