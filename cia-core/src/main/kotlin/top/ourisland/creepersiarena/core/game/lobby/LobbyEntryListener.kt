package top.ourisland.creepersiarena.core.game.lobby

import org.bukkit.event.EventHandler
import org.bukkit.event.Listener
import org.bukkit.event.player.PlayerMoveEvent
import top.ourisland.creepersiarena.core.game.SessionRoster
import top.ourisland.creepersiarena.game.api.PlayerState
import top.ourisland.creepersiarena.game.runtime.player.PlayerAction

class LobbyEntryListener(
    private val lobby: LobbyService,
    private val players: SessionRoster,
) : Listener {

    @EventHandler(ignoreCancelled = true)
    fun onMove(event: PlayerMoveEvent) {
        val player = event.player
        val entry = players.lookup(player) ?: return
        val member = entry.member
        if (member.state != PlayerState.HUB) return

        val zone = lobby.entryZone("hub")
        val inside = zone != null
                && zone.timeMs() > 0
                && zone.contains(player.location)
                && entry.roster.allowEntrance(member)
        when {
            inside && member.entrance == null ->
                players.submit(
                    entry,
                    PlayerAction.EnterZone(zone.timeMs())
                )

            !inside && member.entrance != null ->
                players.submit(
                    entry,
                    PlayerAction.ExitZone
                )
        }
    }

}
