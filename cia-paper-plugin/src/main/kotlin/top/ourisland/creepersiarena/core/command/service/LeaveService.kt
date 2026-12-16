package top.ourisland.creepersiarena.core.command.service

import org.bukkit.entity.Player
import top.ourisland.creepersiarena.core.command.message.CommandMessenger
import top.ourisland.creepersiarena.game.api.PlayerState
import top.ourisland.creepersiarena.game.runtime.player.PlayerAction

internal class LeaveService(private val requests: PlayerRequests) {

    private val messenger = CommandMessenger()

    fun leave(p: Player?) {
        if (p == null) return
        fun missing() =
            messenger.warn(
                p,
                "You are not in a CreepersIArena session."
            )
        requests.request(
            p,
            PlayerAction.Leave,
            { missing() }
        ) { member, roster, accepted ->
            val seconds = roster.settings.leaveSeconds
            when {
                !accepted -> missing()
                member.state == PlayerState.HUB -> Unit
                member.state == PlayerState.IN_GAME && seconds > 0 ->
                    messenger.infoMini(p, "Returning to hub in <gold>${seconds}s</gold>...")

                else -> messenger.success(p, "Returned to hub.")
            }
        }
    }

}
