package top.ourisland.creepersiarena.core.command.service

import org.bukkit.entity.Player
import top.ourisland.creepersiarena.core.bootstrap.BootstrapRuntime
import top.ourisland.creepersiarena.core.command.message.CommandMessenger
import top.ourisland.creepersiarena.core.game.flow.LeavePlan
import top.ourisland.creepersiarena.core.game.flow.LeaveReason
import top.ourisland.creepersiarena.core.game.flow.PlayerActions

class LeaveService(
    private val rt: BootstrapRuntime
) {

    private val messenger = CommandMessenger()

    fun leave(p: Player?) {
        if (p == null) return

        val flow = rt.requireService(PlayerActions::class.java)
        when (val plan = flow.requestLeaveToHub(p, LeaveReason.COMMAND)) {
            LeavePlan.NotPlayer ->
                messenger.error(p, "Only players can use this command.")

            LeavePlan.NotInSession ->
                messenger.warn(p, "You are not in a CreepersIArena session.")

            LeavePlan.AlreadyInHub ->
                messenger.warn(p, "You are already in the hub.")

            LeavePlan.Immediate ->
                messenger.success(p, "Returned to hub.")

            is LeavePlan.Scheduled ->
                messenger.infoMini(
                    p,
                    "Returning to hub in <gold>${plan.seconds}s</gold>..."
                )
        }
    }

}
