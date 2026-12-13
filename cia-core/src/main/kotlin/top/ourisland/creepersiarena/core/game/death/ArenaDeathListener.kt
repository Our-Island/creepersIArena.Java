package top.ourisland.creepersiarena.core.game.death

import org.bukkit.event.EventHandler
import org.bukkit.event.Listener
import org.bukkit.event.entity.PlayerDeathEvent
import org.bukkit.event.player.PlayerRespawnEvent
import top.ourisland.creepersiarena.api.game.player.PlayerSessionStore
import top.ourisland.creepersiarena.core.game.flow.PlayerActions

class ArenaDeathListener(
    private val store: PlayerSessionStore,
    private val resolution: DeathResolutionService,
    private val actions: PlayerActions,
) : Listener {

    @EventHandler
    fun onDeath(event: PlayerDeathEvent) = resolution.handleDeath(event)

    @EventHandler
    fun onRespawn(event: PlayerRespawnEvent) {
        val player = event.player
        if (store.get(player) == null) return
        actions.onPlayerRespawnEvent(player, event::setRespawnLocation)
    }

}
