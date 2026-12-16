package top.ourisland.creepersiarena.core.game.flow

import org.bukkit.GameMode
import org.bukkit.World
import org.bukkit.entity.Player
import org.bukkit.event.EventHandler
import org.bukkit.event.Listener
import org.bukkit.event.block.BlockBreakEvent
import org.bukkit.event.entity.*
import org.bukkit.event.player.PlayerDropItemEvent
import org.bukkit.event.player.PlayerMoveEvent
import org.bukkit.event.player.PlayerPortalEvent
import top.ourisland.creepersiarena.core.config.ConfigManager
import top.ourisland.creepersiarena.core.game.lobby.LobbyService
import top.ourisland.creepersiarena.core.player.SessionRoster
import top.ourisland.creepersiarena.game.api.PlayerState

class PlayerStateRulesListener(
    private val store: SessionRoster,
    private val lobbyService: LobbyService,
    private val configManager: ConfigManager,
) : Listener {

    @EventHandler(ignoreCancelled = true)
    fun onMove(e: PlayerMoveEvent) {
        if (!e.hasChangedBlock()) return
        val p = e.player
        if (p.gameMode != GameMode.ADVENTURE) return
        val id = when (store.state(p)) {
            PlayerState.HUB -> "hub"
            PlayerState.RESPAWN -> "death"
            else -> return
        }
        val region = lobbyService.lobbyRegion(id) ?: return
        if (!region.contains(e.to)) e.to = region.clampXZ(e.to)
    }

    @EventHandler(ignoreCancelled = true)
    fun onDamage(e: EntityDamageEvent) {
        val p = e.entity as? Player ?: return
        val st = store.state(p) ?: return
        if (st == PlayerState.HUB || st == PlayerState.RESPAWN) {
            e.isCancelled = true
        }
    }

    @EventHandler(ignoreCancelled = true)
    fun onPvp(e: EntityDamageByEntityEvent) {
        val damager = e.damager as? Player ?: return
        val st = store.state(damager) ?: return
        if (st != PlayerState.IN_GAME) {
            e.isCancelled = true
        }
    }

    @EventHandler(ignoreCancelled = true)
    fun onBreak(e: BlockBreakEvent) {
        val st = store.state(e.player) ?: return
        if (st != PlayerState.IN_GAME) e.isCancelled = true
    }

    @EventHandler(ignoreCancelled = true)
    fun onDrop(e: PlayerDropItemEvent) {
        val st = store.state(e.player) ?: return
        if (st != PlayerState.IN_GAME) e.isCancelled = true
    }

    @EventHandler(ignoreCancelled = true)
    fun onPickup(e: EntityPickupItemEvent) {
        val p = e.entity as? Player ?: return
        val st = store.state(p) ?: return
        if (st != PlayerState.IN_GAME) e.isCancelled = true
    }

    @EventHandler(ignoreCancelled = true)
    fun onExhaust(e: EntityExhaustionEvent) {
        if (e.entity !is Player) return
        e.isCancelled = true
    }

    @EventHandler(ignoreCancelled = true)
    fun onAirChange(e: EntityAirChangeEvent) {
        val p = e.entity as? Player ?: return
        val st = store.state(p) ?: return
        if (st != PlayerState.IN_GAME) e.isCancelled = true
    }

    @EventHandler(ignoreCancelled = true)
    fun onPlayerPortal(e: PlayerPortalEvent) {
        if (configManager.globalConfig.world.portalsEnabled) return
        if (e.to.world?.environment == World.Environment.NETHER) {
            e.isCancelled = true
        }
    }

}
