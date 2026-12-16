package top.ourisland.creepersiarena.core.player

import org.bukkit.event.EventHandler
import org.bukkit.event.Listener
import org.bukkit.event.player.PlayerJoinEvent
import org.bukkit.event.player.PlayerQuitEvent

class PlayerDataListener(private val data: PlayerDataService) : Listener {

    @EventHandler
    fun onJoin(event: PlayerJoinEvent) {
        val player = event.player
        data.loadAsync(player.uniqueId, player.name)
    }

    @EventHandler
    fun onQuit(event: PlayerQuitEvent) =
        data.saveAndUnloadAsync(event.player.uniqueId)

}
