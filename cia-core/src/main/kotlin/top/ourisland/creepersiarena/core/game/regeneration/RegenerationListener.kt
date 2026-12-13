package top.ourisland.creepersiarena.core.game.regeneration

import org.bukkit.Location
import org.bukkit.entity.Player
import org.bukkit.entity.Projectile
import org.bukkit.event.EventHandler
import org.bukkit.event.EventPriority.MONITOR
import org.bukkit.event.Listener
import org.bukkit.event.block.Action
import org.bukkit.event.entity.EntityDamageByEntityEvent
import org.bukkit.event.entity.EntityDamageEvent
import org.bukkit.event.entity.EntityShootBowEvent
import org.bukkit.event.entity.PlayerDeathEvent
import org.bukkit.event.player.*
import org.bukkit.inventory.EquipmentSlot
import top.ourisland.creepersiarena.core.game.regeneration.RegenerationBreakReason.*
import kotlin.math.abs
import kotlin.math.hypot

class RegenerationListener(private val regeneration: RegenerationService) : Listener {

    @EventHandler(priority = MONITOR, ignoreCancelled = true)
    fun onDamaged(event: EntityDamageEvent) {
        regeneration.breakRest(
            event.entity as? Player ?: return,
            DAMAGED
        )
    }

    @EventHandler(priority = MONITOR, ignoreCancelled = true)
    fun onDealDamage(event: EntityDamageByEntityEvent) {
        val player = when (val damager = event.damager) {
            is Player -> damager
            is Projectile -> damager.shooter as? Player
            else -> null
        }
        regeneration.breakRest(player ?: return, DEALT_DAMAGE)
    }

    @EventHandler(priority = MONITOR, ignoreCancelled = true)
    fun onMove(event: PlayerMoveEvent) {
        val reason = regeneration.config().movement(event.from, event.to) ?: return
        regeneration.breakRest(event.player, reason)
    }

    @EventHandler(priority = MONITOR, ignoreCancelled = true)
    fun onToggleSneak(event: PlayerToggleSneakEvent) {
        if (!event.isSneaking) regeneration.breakRest(event.player, MOVED)
    }

    @EventHandler(priority = MONITOR)
    fun onInteract(event: PlayerInteractEvent) {
        if (event.hand != EquipmentSlot.HAND || event.item == null)
            return
        if (event.action == Action.RIGHT_CLICK_AIR || event.action == Action.RIGHT_CLICK_BLOCK) {
            regeneration.breakRest(event.player, USED_ITEM)
        }
    }

    @EventHandler(priority = MONITOR, ignoreCancelled = true)
    fun onShoot(event: EntityShootBowEvent) {
        regeneration.breakRest(
            event.entity as? Player ?: return,
            SHOT_PROJECTILE
        )
    }

    @EventHandler(priority = MONITOR, ignoreCancelled = true)
    fun onConsume(event: PlayerItemConsumeEvent) =
        regeneration.breakRest(event.player, USED_ITEM)

    @EventHandler(priority = MONITOR)
    fun onQuit(event: PlayerQuitEvent) =
        regeneration.clear(event.player)

    @EventHandler(priority = MONITOR)
    fun onKick(event: PlayerKickEvent) =
        regeneration.clear(event.player)

    @EventHandler(priority = MONITOR)
    fun onDeath(event: PlayerDeathEvent) =
        regeneration.clear(event.player)

    @EventHandler(priority = MONITOR, ignoreCancelled = true)
    fun onTeleport(event: PlayerTeleportEvent) =
        regeneration.breakRest(event.player, LEFT_GAME)

}

internal fun RegenerationConfig.movement(from: Location, to: Location): RegenerationBreakReason? {
    val moved = from.world != to.world
            || hypot(to.x - from.x, to.z - from.z) > stationaryHorizontalEpsilon()
            || abs(to.y - from.y) > maxVerticalDelta()
    return when {
        !moved -> null
        to.y > from.y -> JUMPED
        else -> MOVED
    }
}
