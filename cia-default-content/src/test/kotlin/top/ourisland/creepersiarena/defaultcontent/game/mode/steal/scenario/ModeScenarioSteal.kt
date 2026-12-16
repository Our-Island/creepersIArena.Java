package top.ourisland.creepersiarena.defaultcontent.game.mode.steal.scenario

import org.bukkit.GameMode
import org.bukkit.Location
import org.bukkit.entity.Player
import top.ourisland.creepersiarena.api.ability.AbilityId
import top.ourisland.creepersiarena.defaultcontent.DefaultLoadoutService
import top.ourisland.creepersiarena.defaultcontent.DefaultModeIds.STEAL
import top.ourisland.creepersiarena.defaultcontent.game.mode.steal.config.StealArenaConfig
import top.ourisland.creepersiarena.defaultcontent.game.mode.steal.config.StealModeConfig
import top.ourisland.creepersiarena.defaultcontent.game.mode.steal.paper.StealEffects
import top.ourisland.creepersiarena.defaultcontent.game.mode.steal.paper.StealLoadout
import top.ourisland.creepersiarena.defaultcontent.game.mode.steal.paper.StealLobbyUi
import top.ourisland.creepersiarena.defaultcontent.game.mode.steal.paper.StealPresentation
import top.ourisland.creepersiarena.defaultcontent.game.mode.steal.rules.StealFrame
import top.ourisland.creepersiarena.defaultcontent.game.mode.steal.rules.StealMining
import top.ourisland.creepersiarena.defaultcontent.game.mode.steal.rules.StealPlayerRules
import top.ourisland.creepersiarena.game.api.PlayerState.HUB
import top.ourisland.creepersiarena.game.api.player.LobbySelection
import top.ourisland.creepersiarena.game.api.player.Member
import top.ourisland.creepersiarena.game.runtime.player.PlayerAction
import top.ourisland.creepersiarena.game.runtime.player.PlayerEffect
import top.ourisland.creepersiarena.game.runtime.player.Presentation
import top.ourisland.creepersiarena.paper.api.LobbyKits
import top.ourisland.creepersiarena.paper.api.PaperTasks
import top.ourisland.creepersiarena.paper.api.point

internal class ModeScenarioSteal(
    anchor: Location,
    private val players: List<Player>,
    config: StealModeConfig,
    arena: StealArenaConfig,
    kits: LobbyKits,
    tasks: PaperTasks,
) : AutoCloseable {

    private val rules = StealPlayerRules(
        config,
        anchor.point().copy(y = anchor.y + 8),
        emptyMap(),
        arena.redstoneTargetCount,
        arena.tourPoints.size,
    )
    private val session = ModeScenarioSession(STEAL, rules, anchor, players)
    private val lobby = StealLobbyUi(kits)
    private val presentation = StealPresentation(config, arena, rules.target, lobby, tasks)
    private val mining = StealMining(session.roster.session(), rules.target)
    private val effects = StealEffects.Session(arena, lobby, presentation, mining)
    private val loadout = StealLoadout(
        DefaultLoadoutService(
            { null },
            { emptyList() },
            { _, _, _ -> },
        ) { 0 },
        kits,
        config.mineCooldownSeconds,
    )

    val roster get() = session.roster
    val state get() = roster.mode.match
    val view get() = StealEffects.View(roster, state, effects)
    val round get() = mining.round(roster)

    fun member(player: Player) =
        session.member(player)

    fun configure(disabled: Set<AbilityId>) =
        session.configure(disabled)

    fun act(player: Player, action: PlayerAction) =
        session.act(player, action)

    fun toggle(member: Member) {
        val player = players.single { it.uniqueId == member.connection.player.value }
        check(member == member(player))
        act(player, PlayerAction.ToggleReady)
        val ready = member(player).participation != null
        val count = roster.members.values.count { it.participation != null }
        lobby.decorate(player.inventory, ready, count, players.size)
        lobby.feedback(player, ready)
    }

    private fun Member.selection() = LobbySelection(job, team, page)

    fun tick(): List<Presentation> {
        val result = session.step(mining.advance(roster))
        for (frame in result.filterIsInstance<StealFrame>()) {
            val choices = frame.audience
                    .filter { it.state == HUB }
                    .associate {
                        it.connection.player.value to it.selection()
                    }
            val ready = frame.audience.mapNotNullTo(mutableSetOf()) {
                it.participation?.player?.value
            }
            val work = presentation.render(
                frame.match,
                frame.effects,
                players,
                choices,
                ready
            )
            check(work.isDone && !work.isCompletedExceptionally)
        }
        val updates = result.filterIsInstance<PlayerEffect>()
        for ((_, connection, _, presentation) in updates) {
            val player = players.single { it.uniqueId == connection.player.value }
            when (presentation) {
                Presentation.EnterGame -> loadout.enter(player, member(player).selection(), state)
                Presentation.Adventure -> player.gameMode = GameMode.ADVENTURE
                Presentation.Spectator -> player.gameMode = GameMode.SPECTATOR
                else -> Unit
            }
        }
        mining.round(roster)
        return updates.map { it.presentation }
    }

    override fun close() {
        mining.close()
        val cleanup = presentation.close()
        check(cleanup.isDone && !cleanup.isCompletedExceptionally)
    }

}
