package top.ourisland.creepersiarena.core.game.mutation

import org.bukkit.event.EventHandler
import org.bukkit.event.EventPriority.MONITOR
import org.bukkit.event.Listener
import org.bukkit.event.player.PlayerKickEvent
import org.bukkit.event.player.PlayerQuitEvent
import top.ourisland.creepersiarena.api.game.death.ArenaPlayerDeathResolvedEvent

class MutationListener(private val mutation: MutationService) : Listener {

    @EventHandler(priority = MONITOR)
    fun onDeathResolved(event: ArenaPlayerDeathResolvedEvent) =
        mutation.nudgeFromDeath()

    @EventHandler(priority = MONITOR)
    fun onQuit(event: PlayerQuitEvent) =
        mutation.clearPlayer(event.player)

    @EventHandler(priority = MONITOR)
    fun onKick(event: PlayerKickEvent) =
        mutation.clearPlayer(event.player)

}
