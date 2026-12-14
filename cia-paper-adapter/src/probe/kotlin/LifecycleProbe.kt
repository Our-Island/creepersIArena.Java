package probe

import org.bukkit.Bukkit
import org.bukkit.entity.Player
import org.bukkit.plugin.Plugin
import top.ourisland.creepersiarena.api.ability.AbilityDecision
import top.ourisland.creepersiarena.api.ability.CoreAbilities
import top.ourisland.creepersiarena.api.game.mode.context.JoinSource
import top.ourisland.creepersiarena.game.api.*
import top.ourisland.creepersiarena.game.api.player.*
import top.ourisland.creepersiarena.game.runtime.GameDefinitionRegistry
import top.ourisland.creepersiarena.game.runtime.GameSessionManager
import top.ourisland.creepersiarena.game.runtime.RunningSession
import top.ourisland.creepersiarena.game.runtime.player.*
import top.ourisland.creepersiarena.paper.adapter.*
import top.ourisland.creepersiarena.paper.api.TaskResult
import java.util.*
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.future.await

internal class LifecycleProbe(
    private val scope: CoroutineScope,
    private val scheduler: PaperScheduler,
    private val plugin: Plugin,
    private val scenario: ProbeScenario
) : PlayerView {

    private data class State(
        val phase: PhaseInstanceId
    ) : GameState

    private val logger = plugin.slF4JLogger

    private val kits = Channel<PlayerId>(Channel.UNLIMITED)
    private val entered = Channel<PlayerId>(Channel.UNLIMITED)
    private val online = Channel<PlayerId>(Channel.UNLIMITED)
    private val departures = Channel<PlayerId>(Channel.UNLIMITED)

    private val connections = PlayerLifecycleManager { connection, reason ->
        check(reason == Departure.QUIT) { "Unexpected departure reason: $reason" }
        departures.trySend(connection.player).getOrThrow()
    }
    private val definitions = GameDefinitionRegistry()
    private val sessions = GameSessionManager(
        scope,
        definitions,
        { listOf(ArenaId("first"), ArenaId("second")) },
        PlayerPresentation(
            scheduler,
            connections,
            ::active,
            this
        ) { _, _ -> null },
        logger
    )
    private val coordinator = GameCoordinator(connections, sessions) {
        online.send(it.connection.player)
    }

    val listener = PlayerConnections(scope, scheduler, coordinator, logger)

    private fun active(): RunningSession? =
        sessions.active()

    override fun refresh(
        player: Player,
        member: Member,
        roster: RosterSnapshot<*>,
        kit: Kit
    ) {
        check(Bukkit.isOwnedByCurrentRegion(player))
        check(kit == Kit.HUB) { "Expected HUB kit, got $kit" }
        kits.emit(player)
    }

    override fun enter(
        player: Player,
        member: Member,
        roster: RosterSnapshot<*>
    ) {
        check(Bukkit.isOwnedByCurrentRegion(player))
        check(player.location.blockX == scenario.spawn.x.toInt()) {
            "Unexpected entry X: ${player.location.blockX}"
        }
        entered.emit(player)
    }

    override fun saveJob(player: Player, job: Presentation.SaveJob) =
        error("Unexpected job")

    override fun insideEntrance(player: Player) =
        true

    override fun alreadyInHub(player: Player) =
        error("Unexpected leave")

    suspend fun exercise(players: Collection<UUID>) {
        val home = scenario.home.centerPoint()
        val spawn = scenario.spawn.centerPoint()
        val ids = players.map(::PlayerId)
        val expectedIds = ids.toSet()

        val settings = PlayerSettings(
            home,
            home,
            spawn,
            2,
            1,
            emptyList(),
            mapOf(CoreAbilities.RESPAWN_COUNTDOWN to AbilityRule(AbilityDecision.ALLOW))
        )
        val mode = GameModeId(ContentId(Namespace("probe"), "lifecycle"))

        definitions.register(SessionPlayerModes(connections).define(mode) {
            PlayerModeConfig(settings, createRules(spawn))
        })
        online.expectAll(expectedIds)

        val first = coordinator.start(mode)
        kits.expectAll(expectedIds)
        coordinator.reload(ids) { settings }
        kits.expectAll(expectedIds)

        val old = first.member(ids.first())
        val staleJoin = first.prepare(
            PlayerInput(
                old,
                PlayerAction.Join(JoinSource.HUB_REQUEST)
            ),
            old.participation
        )
        for (id in ids) {
            val command = PlayerInput(
                first.member(id),
                PlayerAction.Join(JoinSource.HUB_REQUEST)
            )
            check(first.send(command).outcome == Outcome.ACCEPTED)
        }
        entered.expectAll(expectedIds)

        verifyRespawn(first, ids.first())

        val next = coordinator.start(mode)
        kits.expectAll(expectedIds)
        check(next.send(staleJoin).outcome == Outcome.STALE)
        check(next.member(ids.first()).participation != old.participation)
        logger.info("LIFECYCLE PASS reload, transfer, rotation and stale input")
    }

    suspend fun verifyDepartures(players: Collection<UUID>) {
        val expected = players.map(::PlayerId).toSet()
        departures.expectAll(expected)

        val session = requireNotNull(active())
        check(session.roster().members.isEmpty())
        coordinator.close()
    }

    private fun createRules(spawn: Point) = object : PlayerRules<State> {
        override fun initial(context: Creation) =
            State(PhaseInstanceId(context.session.value))

        override fun phase(state: State) =
            state.phase

        override fun join(
            state: State,
            member: Member,
            source: JoinSource
        ) =
            when (source) {
                JoinSource.SERVER_JOIN -> Destination.AttachedHub
                else -> Destination.Game
            }

        override fun spawn(view: RosterView<State>, member: Member) =
            spawn

        override fun respawn(view: RosterView<State>, member: Member) =
            Respawn.Countdown(0)

    }

    private suspend fun verifyRespawn(
        session: RunningSession,
        victim: PlayerId
    ) {
        val events = PlayerEvents(
            connections,
            ::active,
            logger
        )
        runGlobal { PaperEventBridge.register(plugin, events) }
        try {
            val previous = session.member(victim)
            val result = PaperEffects(scheduler).player(victim.value) { it.health = 0.0 }
            check(result == TaskResult.COMPLETED)
            check(entered.receive() == victim)

            val respawned = session.member(victim)
            check(!respawned.dead && respawned.operation != previous.operation)
            check(respawned.participation == previous.participation)
        } finally {
            runGlobal { PaperEventBridge.unregister(events) }
        }
        logger.info("RESPAWN PASS verified next-tick re-entry on the destination owner")
    }

    private suspend fun runGlobal(action: () -> Unit) {
        val task = scheduler.global(0, action)
        check(task.completion().await() == TaskResult.COMPLETED)
    }

    private fun Channel<PlayerId>.emit(player: Player) {
        trySend(PlayerId(player.uniqueId)).getOrThrow()
    }

    private suspend fun Channel<PlayerId>.expectAll(expected: Set<PlayerId>) {
        val received = List(expected.size) { receive() }.toSet()
        check(received == expected) { "Expected $expected, but received $received" }
    }

    private fun RunningSession.roster(): RosterSnapshot<*> =
        snapshot() as RosterSnapshot<*>

    private fun RunningSession.member(id: PlayerId): Member =
        roster().members.getValue(id)

    private fun Position.centerPoint(): Point =
        Point(world, x + 0.5, y, z + 0.5)

}
