package top.ourisland.creepersiarena.defaultcontent

import top.ourisland.creepersiarena.defaultcontent.game.mode.battle.rules.BattleState
import top.ourisland.creepersiarena.defaultcontent.game.mode.steal.paper.StealLoadout
import top.ourisland.creepersiarena.defaultcontent.game.mode.steal.paper.StealLobbyUi
import top.ourisland.creepersiarena.defaultcontent.game.mode.steal.rules.StealSessionState
import top.ourisland.creepersiarena.game.api.PlayerState
import top.ourisland.creepersiarena.paper.api.LobbyKits
import top.ourisland.creepersiarena.paper.api.PlayerInventoryUpdate
import top.ourisland.creepersiarena.paper.api.PlayerInventoryUpdate.Reason

internal class DefaultInventory(
    private val kit: DefaultLoadoutService,
    private val lobby: LobbyKits,
) {

    private val waiting = StealLobbyUi(lobby)

    fun update(event: PlayerInventoryUpdate) {
        when (val state = event.roster.mode) {
            is BattleState ->
                if (event.reason == Reason.ENTER)
                    kit.enterBattle(event.player, event.selection)

            is StealSessionState ->
                steal(event, state)
        }
    }

    private fun steal(event: PlayerInventoryUpdate, state: StealSessionState) {
        if (event.reason == Reason.ENTER) {
            StealLoadout(
                kit,
                lobby,
                state.config.mineCooldownSeconds
            ).enter(
                event.player,
                event.selection,
                state.match
            )
            return
        }
        if (!state.match.waiting || event.member.state != PlayerState.HUB)
            return
        val members = event.roster.members.values
        val ready = event.member.participation != null
        waiting.decorate(
            event.player.inventory,
            ready,
            members.count { it.participation != null },
            state.config.requiredReadyPlayers(members.size),
        )
        when (event.reason) {
            Reason.READY -> waiting.feedback(event.player, ready)
            Reason.ATTACHED_HUB -> waiting.joined(event.player)
            else -> Unit
        }
    }

}
