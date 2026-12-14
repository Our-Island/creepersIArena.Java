package top.ourisland.creepersiarena.paper.api

import org.bukkit.entity.Player
import top.ourisland.creepersiarena.game.api.player.LobbySelection
import top.ourisland.creepersiarena.game.api.player.Member
import top.ourisland.creepersiarena.game.api.player.RosterView

/** Delivered synchronously on the player owner. Retain only detached roster values. */
class PlayerInventoryUpdate(
    val player: Player,
    val member: Member,
    val roster: RosterView<*>,
    val reason: Reason,
) {

    enum class Reason {

        ENTER,
        REFRESH,
        READY,
        ATTACHED_HUB

    }

    val selection = LobbySelection(
        member.job,
        member.team,
        member.page
    )

}
