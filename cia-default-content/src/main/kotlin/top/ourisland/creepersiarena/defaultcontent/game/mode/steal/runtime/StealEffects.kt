package top.ourisland.creepersiarena.defaultcontent.game.mode.steal.runtime

import org.bukkit.Bukkit
import top.ourisland.creepersiarena.defaultcontent.DefaultModeIds
import top.ourisland.creepersiarena.defaultcontent.game.mode.steal.config.StealArenaConfig
import top.ourisland.creepersiarena.defaultcontent.game.mode.steal.config.StealModeConfig
import top.ourisland.creepersiarena.defaultcontent.game.mode.steal.runtime.mining.MiningRound
import top.ourisland.creepersiarena.extension.api.EffectBinding
import top.ourisland.creepersiarena.extension.api.ExtensionContext
import top.ourisland.creepersiarena.game.api.GameSessionId
import top.ourisland.creepersiarena.game.api.GameSnapshot
import top.ourisland.creepersiarena.game.api.PlayerState
import top.ourisland.creepersiarena.game.api.player.*
import top.ourisland.creepersiarena.paper.api.LobbyKits
import top.ourisland.creepersiarena.paper.api.PaperTasks
import top.ourisland.creepersiarena.paper.api.SessionSettings
import top.ourisland.creepersiarena.paper.api.point
import java.util.concurrent.CompletableFuture
import java.util.concurrent.ConcurrentHashMap

internal class StealEffects(private val context: ExtensionContext) {

    class View(
        val roster: RosterView<*>,
        val state: StealState,
        val session: Session,
    ) {

        val lobby get() = session.lobby
        val arena get() = session.arena

    }

    class Session(
        val arena: StealArenaConfig,
        val lobby: StealLobbyUi,
        val presentation: StealPresentation,
        val mining: StealMining,
    )

    private val active = ConcurrentHashMap<GameSessionId, Session>()
    private val sessions = context.requireService(SessionData::class.java)

    private val rosters = context.requireService(ActiveRoster::class.java)

    fun current(): View? {
        val roster = rosters.current() ?: return null
        val state = roster.mode as? StealSessionState ?: return null
        val session = active[roster.session()] ?: return null
        return View(roster, state.match, session)
    }

    val mode = context.requireService(PlayerModes::class.java).define(DefaultModeIds.STEAL) {
        val settings = context.requireService(SessionSettings::class.java).resolve(it)
        val config = StealModeConfig.from(settings.config)
        val arena = StealArenaConfig.from(settings.arena)
        val rules = StealPlayerRules(
            config,
            arena.spectatorFallbackOrAnchor(settings.arena).point(),
            settings.spawns,
            arena.redstoneTargetCount(),
            arena.tourPoints.size,
        )
        val lobby = StealLobbyUi(context.requireService(LobbyKits::class.java))
        val presentation = StealPresentation(
            config,
            arena,
            rules.target,
            lobby,
            context.requireService(PaperTasks::class.java),
        )
        active[it.session] = Session(
            arena,
            lobby,
            presentation,
            StealMining(it.session, rules.target)
        )
        PlayerModeConfig(settings.players, rules)
    }

    val binding = EffectBinding(StealFrame::class.java) { id, frame ->
        val presentation = active
                .getValue(id.session).presentation
        val present = frame.audience
                .filter {
                    sessions.current(it.connection.player) == it.connection
                }
        val players = present
                .mapNotNull {
                    Bukkit.getPlayer(it.connection.player.value)
                }
        val choices = present
                .filter { it.state == PlayerState.HUB }
                .associate {
                    it.connection.player.value to LobbySelection(it.job, it.team, it.page)
                }
        val ready = present.mapNotNullTo(mutableSetOf()) { it.participation?.player?.value }
        presentation.render(
            frame.match,
            frame.effects,
            players,
            choices,
            ready
        ).thenApply { null }
    }

    fun capture(snapshot: GameSnapshot): MiningRound.Frame? {
        if (snapshot !is RosterView<*>) return null
        return active[snapshot.session()]?.mining?.advance(snapshot)
    }

    fun clear(session: GameSessionId): CompletableFuture<Void> {
        val game = active.remove(session)
            ?: return CompletableFuture.completedFuture(null)
        game.mining.close()
        return game.presentation.close()
    }

}
