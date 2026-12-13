package top.ourisland.creepersiarena.paper.adapter

import org.bukkit.entity.Player
import org.bukkit.event.EventHandler
import org.bukkit.event.Listener
import org.bukkit.event.entity.EntityDamageByEntityEvent
import org.bukkit.event.entity.EntityDamageEvent
import org.bukkit.event.entity.PlayerDeathEvent
import org.bukkit.event.player.PlayerRespawnEvent
import org.slf4j.Logger
import top.ourisland.creepersiarena.api.game.death.StandardDeathCauses
import top.ourisland.creepersiarena.game.api.*
import top.ourisland.creepersiarena.game.api.player.Member
import top.ourisland.creepersiarena.game.api.player.PlayerRules
import top.ourisland.creepersiarena.game.runtime.RunningSession
import top.ourisland.creepersiarena.game.runtime.player.*
import java.util.*

class PlayerEvents<S : GameState>(
    private val type: Class<S>,
    private val rules: PlayerRules<S>,
    private val connections: PlayerLifecycleManager,
    private val active: () -> RunningSession?,
    private val logger: Logger
) : Listener {

    @EventHandler(ignoreCancelled = true)
    fun onDamage(event: EntityDamageEvent) {
        val player = event.entity as? Player
            ?: return

        submit(player) { view, _ ->
            val attacker = (event as? EntityDamageByEntityEvent)?.damageSource?.causingEntity
                    ?.let { view.players()[PlayerId(it.uniqueId)]?.participation }
            val cause = CoreDeathCauseMapper.fromDamageCause(event.cause)
            PlayerAction.Damage(
                attacker,
                CoreDeathCauseMapper.isExplicitEnvironmentalDamage(event.cause),
                when {
                    attacker != null
                            && cause == StandardDeathCauses.GENERIC -> StandardDeathCauses.DIRECT_HIT

                    else -> cause
                }
            )
        }
    }

    @EventHandler
    fun onDeath(event: PlayerDeathEvent) {
        submit(event.entity) { view, _ ->
            event.drops.clear()
            event.droppedExp = 0
            event.deathMessage(null)
            val killer = event.entity.killer?.uniqueId
                    ?.let { view.players()[PlayerId(it)] }
            val cause = event.entity.lastDamageCause?.cause
                    ?.let(CoreDeathCauseMapper::fromDamageCause)
            PlayerAction.Death(killer?.participation, cause)
        }
    }

    @EventHandler
    fun onRespawn(event: PlayerRespawnEvent) {
        submit(event.player) { view, member ->
            val plan = rules.plan(view, member)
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
        action: (RosterSnapshot<S>, Member) -> PlayerAction
    ) {
        val session = active() ?: return
        val view = session.snapshot() as? RosterSnapshot<*> ?: return
        if (!type.isInstance(view.mode)) return

        @Suppress("UNCHECKED_CAST")
        val roster = view as RosterSnapshot<S>
        val member = roster.members[PlayerId(player.uniqueId)] ?: return
        if (!connections.current(member.connection) || member.state != PlayerState.IN_GAME) return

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
