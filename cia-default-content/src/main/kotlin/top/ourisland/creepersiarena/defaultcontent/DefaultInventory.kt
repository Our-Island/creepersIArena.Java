package top.ourisland.creepersiarena.defaultcontent

import top.ourisland.creepersiarena.defaultcontent.game.mode.battle.BattleState
import top.ourisland.creepersiarena.defaultcontent.game.mode.steal.runtime.StealLoadout
import top.ourisland.creepersiarena.defaultcontent.game.mode.steal.runtime.StealLobbyUi
import top.ourisland.creepersiarena.defaultcontent.game.mode.steal.runtime.StealSessionState
import top.ourisland.creepersiarena.extension.api.ExtensionContext
import top.ourisland.creepersiarena.game.api.PlayerState
import top.ourisland.creepersiarena.paper.api.*
import top.ourisland.creepersiarena.paper.api.PlayerInventoryUpdate.Reason

internal class DefaultInventory(context: ExtensionContext) {

    private val kit = DefaultLoadoutService(
        context.requireService(JobLookup::class.java),
        context.requireService(JobSkills::class.java),
        context.requireService(SkillHotbar::class.java),
        context.requireService(SkillTicks::class.java)::nowTick,
    )
    private val lobby = context.requireService(LobbyKits::class.java)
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
