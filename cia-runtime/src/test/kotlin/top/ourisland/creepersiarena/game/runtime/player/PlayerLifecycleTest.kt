package top.ourisland.creepersiarena.game.runtime.player

import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test
import org.slf4j.helpers.NOPLogger.NOP_LOGGER
import top.ourisland.creepersiarena.api.ability.AbilityDecision
import top.ourisland.creepersiarena.api.ability.AbilityId
import top.ourisland.creepersiarena.api.ability.CoreAbilities
import top.ourisland.creepersiarena.api.game.death.DeathMessageLabel
import top.ourisland.creepersiarena.api.game.death.StandardDeathCauses
import top.ourisland.creepersiarena.api.game.mode.context.JoinSource
import top.ourisland.creepersiarena.api.game.team.TeamId
import top.ourisland.creepersiarena.api.job.JobId
import top.ourisland.creepersiarena.game.api.*
import top.ourisland.creepersiarena.game.api.player.*
import top.ourisland.creepersiarena.game.runtime.GameDefinitionRegistry
import top.ourisland.creepersiarena.game.runtime.GameSessionManager
import top.ourisland.creepersiarena.game.runtime.player.PlayerAction.*
import java.util.*
import kotlinx.coroutines.*
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest

@OptIn(ExperimentalCoroutinesApi::class)
class PlayerLifecycleTest {

    private data class State(
        val phase: PhaseInstanceId = PhaseInstanceId(UUID.randomUUID()),
        val departures: Int = 0
    ) : GameState

    private data object Crash : GameCommand

    private val player = PlayerId(UUID.randomUUID())
    private val other = PlayerId(UUID.randomUUID())
    private val mode = GameModeId(ContentId(Namespace("sample"), "match"))
    private val hub = Point(UUID.randomUUID(), 1.0, 60.0, 2.0)
    private val death = hub.copy(y = 80.0)
    private val arena = hub.copy(y = 100.0)
    private val jobs = listOf(JobId.parse("test:a"), JobId.parse("test:b"))
    private val teams = listOf(TeamId.numbered(1), TeamId.numbered(2))
    private val retired = mutableListOf<Departure>()
    private val connections = PlayerLifecycleManager { _, reason -> retired += reason }
    private val effects = mutableListOf<GameEffect>()
    private val returned = mutableListOf<Connection>()
    private var request: Destination = Destination.Game
    private var decision: Respawn = Respawn.Countdown(2)
    private var countdown = true
    private var streaks = true
    private var entrance = true
    private var step = emptyList<ModeAction>()

    private fun settings(
        leave: Int = 2,
        fallback: DisabledRespawn = DisabledRespawn.IMMEDIATE_RESPAWN,
        respawn: AbilityDecision = AbilityDecision.PASS
    ) =
        PlayerSettings(
            hub,
            death,
            arena,
            leave,
            1,
            jobs,
            mapOf(
                CoreAbilities.RESPAWN_COUNTDOWN to AbilityRule(respawn),
                CoreAbilities.KILL_STREAK to AbilityRule(AbilityDecision.ALLOW)
            ),
            fallback
        )

    private val rules = object : PlayerRules<State> {
        override fun initial(context: Creation) =
            State()

        override fun phase(state: State) =
            state.phase

        override fun join(
            state: State,
            member: Member,
            source: JoinSource
        ) =
            when (source) {
                JoinSource.SERVER_JOIN -> Destination.Hub
                else -> request
            }

        override fun leave(state: State, member: Member) =
            state.copy(departures = state.departures + 1)

        override fun spawn(view: RosterView<State>, member: Member) =
            arena

        override fun respawn(view: RosterView<State>, member: Member) =
            decision

        override fun ability(
            state: State,
            member: Member?,
            id: AbilityId
        ) =
            when (id) {
                CoreAbilities.KILL_STREAK if !streaks -> AbilityDecision.DENY
                CoreAbilities.RESPAWN_COUNTDOWN if countdown -> AbilityDecision.ALLOW
                else -> AbilityDecision.PASS
            }

        override fun teams(state: State, member: Member) =
            teams

        override fun allowEntrance(state: State, member: Member) =
            entrance

        override fun advance(view: RosterView<State>, observation: TickObservation?) =
            ModeStep(view.mode, step)

        override fun command(
            state: State,
            input: Envelope,
            members: Map<PlayerId, Member>
        ): ModeStep<State>? {
            if (input.command == Crash)
                error("rule failure")
            return null
        }
    }

    private lateinit var sessions: GameSessionManager
    private lateinit var coordinator: GameCoordinator
    private val session
        get() = requireNotNull(sessions.active())

    @Suppress("UNCHECKED_CAST")
    private val roster
        get() = session.snapshot() as RosterSnapshot<State>

    private fun member(id: PlayerId = player) =
        roster.members.getValue(id)

    private fun scenario(
        configure: (Creation) -> PlayerRules<State> = { rules },
        block: suspend TestScope.() -> Unit
    ) =
        runTest {
            val registry = GameDefinitionRegistry()
            registry.register(SessionPlayerModes(connections).define(mode) {
                PlayerModeConfig(settings(), configure(it))
            })
            sessions = GameSessionManager(
                this,
                registry,
                { listOf(ArenaId("first"), ArenaId("second")) },
                { _, effect ->
                    effects += effect
                    null
                },
                NOP_LOGGER
            )
            coordinator = GameCoordinator(connections, sessions) { returned += it.connection }
            try {
                block()
            } finally {
                coordinator.close()
            }
        }

    private suspend fun act(action: PlayerAction, id: PlayerId = player) {
        assertEquals(
            Outcome.ACCEPTED,
            session.send(PlayerInput(member(id), action)).outcome
        )
    }

    private suspend fun start() {
        coordinator.start(mode)
        coordinator.login(player)
        act(Join(JoinSource.HUB_REQUEST))
    }

    private suspend fun die() {
        act(Death())
        act(RespawnAt(roster.respawnPlan(member())))
    }

    @Test
    fun rotationAndRestartKeepOnlyTheSameConnectionsLobbySelection() =
        scenario {
            val first = coordinator.login(player, jobs.first())
            coordinator.start(mode)
            assertEquals(jobs.first(), member().job)
            act(SelectJob(jobs.last()))
            act(SelectTeam(teams.first()))
            act(NextPage)
            act(Join(JoinSource.HUB_REQUEST))
            act(Leave)
            val old = member()
            coordinator.start(mode)
            assertEquals(first, member().connection)
            assertEquals(jobs.last(), member().job)
            assertEquals(teams.first(), member().team)
            assertEquals(1, member().page)
            assertNotEquals(old.operation, member().operation)
            assertNull(member().participation)
            assertNull(member().leave)

            coordinator.end(roster.session())
            coordinator.start(mode)
            assertEquals(jobs.last(), member().job)
            assertEquals(1, member().page)
            coordinator.login(player, jobs.first())
            assertEquals(jobs.first(), member().job)
            assertNull(member().team)
            assertEquals(0, member().page)
        }

    @Test
    fun failedReplacementReturnsTheSameConnectionToHubWithItsSelection() =
        scenario(configure = { creation ->
            check(creation.arena != ArenaId("second")) { "unavailable settings" }
            rules
        }) {
            coordinator.start(mode, ArenaId("first"))
            val connection = coordinator.login(player, jobs.first())
            act(SelectJob(jobs.last()))

            val failure = runCatching { coordinator.start(mode, ArenaId("second")) }.exceptionOrNull()
            assertEquals("unavailable settings", failure?.message)
            assertNull(sessions.active())
            assertEquals(listOf(connection), returned)

            coordinator.start(mode, ArenaId("first"))
            assertEquals(connection, member().connection)
            assertEquals(jobs.last(), member().job)
        }

    @Test
    fun rotationWaitsForReloadAndUsesItsPublishedSettings() =
        scenario(configure = {
            object : PlayerRules<State> by rules {
                override fun advance(view: RosterView<State>, observation: TickObservation?) =
                    ModeStep(view.mode, rotateArena = true)
            }
        }) {
            start()
            val previous = session
            val resume = CompletableDeferred<Unit>()
            val reload = async(start = CoroutineStart.UNDISPATCHED) {
                coordinator.reload(prepare = {
                    resume.await()
                    settings(7)
                }) { settings(7) }
            }

            assertEquals(Outcome.ACCEPTED, previous.send(LogicalStep()).outcome)
            runCurrent()
            assertSame(previous, session)
            resume.complete(Unit)
            reload.await()
            runCurrent()
            assertNotSame(previous, session)
            assertEquals(7, roster.settings.leaveSeconds)
        }

    @Test
    fun rotationUsesTheSelectedArenasRespawnPolicy() {
        val second = arena.copy(x = 9000.0)
        scenario(configure = { context ->
            val spawn = if (context.arena == ArenaId("first")) arena else second
            object : PlayerRules<State> by rules {
                override fun spawn(view: RosterView<State>, member: Member) = spawn
            }
        }) {
            decision = Respawn.Countdown(0)
            coordinator.login(player)
            coordinator.start(mode, ArenaId("first"))
            act(Join(JoinSource.HUB_REQUEST))
            act(Death())
            val old = roster
            val victim = member()
            val previous = old.respawnPlan(victim)
            assertEquals(arena, previous.point)

            coordinator.start(mode, ArenaId("second"))
            act(Join(JoinSource.HUB_REQUEST))
            act(Death())
            val current = roster.respawnPlan(member())
            assertEquals(second, current.point)
            assertEquals(previous, old.respawnPlan(victim))
            val stale = PlayerInput(member(), RespawnAt(previous))
            assertEquals(Outcome.REJECTED, session.send(stale).outcome)
            act(RespawnAt(current))
        }
    }

    @Test
    fun tourIncludesDetachedAudienceButCannotMoveAReplacementConnection() =
        scenario {
            coordinator.start(mode)
            coordinator.login(player)
            coordinator.login(other)
            step = listOf(player, other).map { ModeAction(member(it), Destination.Spectate()) }
            coordinator.login(other)
            session.send(LogicalStep())
            assertEquals(PlayerState.SPECTATE, member().state)
            assertNotNull(member().participation)
            assertEquals(PlayerState.HUB, member(other).state)
            assertNull(member(other).participation)
        }

    @Test
    fun attachedHubIsDistinctFromDetachedLobbyAndOldConnectionsCannotAct() =
        scenario {
            val first = coordinator.login(player)
            assertEquals(listOf(first), returned)
            coordinator.start(mode)
            assertTrue(roster.players().isEmpty())
            act(SelectJob(jobs.last()))
            act(NextPage)
            assertEquals(1, member().page)
            act(NextPage)
            assertEquals(0, member().page)
            act(CycleTeam)
            assertEquals(teams.first(), member().team)
            act(SelectTeam(teams.last()))
            act(CycleTeam)
            assertNull(member().team)
            request = Destination.AttachedHub
            act(Join(JoinSource.HUB_REQUEST))
            val attached = member()
            assertEquals(PlayerState.HUB, attached.state)
            assertNotNull(attached.participation)
            assertEquals(jobs.last(), attached.job)
            act(Leave)
            assertEquals(attached.participation, member().participation)
            val old = session.prepare(
                PlayerInput(attached, NextPage),
                attached.participation
            )
            val second = coordinator.login(player)
            assertNull(coordinator.loginIfCurrent(player, jobs.last()) { false })
            assertEquals(second, member().connection)
            assertEquals(Outcome.STALE, session.send(old).outcome)
            assertFalse(coordinator.disconnect(first, Departure.QUIT))
            assertTrue(coordinator.disconnect(second, Departure.KICK))
            assertFalse(coordinator.disconnect(second, Departure.QUIT))
            assertEquals(listOf(Departure.RECONNECT, Departure.KICK), retired)
            assertTrue(roster.members.isEmpty())
        }

    @Test
    fun stepProcessesRulesThenRespawnsThenLeavesAndExpiresAttributionLast() =
        scenario {
            start()
            coordinator.login(other)
            act(Join(JoinSource.HUB_REQUEST), other)
            act(Leave)
            die()
            assertNull(member().leave)
            act(Leave, other)
            session.send(LogicalStep())
            runCurrent()
            assertEquals(1, member().respawn?.seconds)
            assertEquals(1, member(other).leave?.seconds)
            assertTrue(effects.filterIsInstance<PlayerEffect>().any {
                (it.presentation as? Presentation.LeaveCountdown)?.deadline?.seconds == 2
            })
            effects.clear()
            session.send(LogicalStep())
            runCurrent()
            assertEquals(PlayerState.IN_GAME, member().state)
            assertEquals(PlayerState.HUB, member(other).state)
            assertNull(member(other).participation)
            assertEquals(40L, roster.combat.tick)
            assertEquals(1, roster.mode.departures)
            val transfers = effects.filterIsInstance<PlayerEffect>().mapNotNull {
                (it.presentation as? Presentation.Transfer)?.point
            }
            assertEquals(listOf(arena, hub), transfers)

            act(Leave)
            step = listOf(ModeAction(member(), Destination.Spectate()))
            session.send(LogicalStep())
            assertNull(member().leave)
            assertEquals(PlayerState.SPECTATE, member().state)
            act(Leave)
            assertNull(member().participation)
        }

    @Test
    fun replacementAndCancellationInvalidateCountdownAndEntranceCallbacks() =
        scenario {
            start()
            act(Leave)
            act(CancelLeave)
            repeat(2) { session.send(LogicalStep()) }
            assertEquals(PlayerState.IN_GAME, member().state)
            die()
            val before = session.prepare(
                PlayerInput(member(), Leave),
                member().participation
            )
            act(Leave)
            assertEquals(PlayerState.HUB, member().state)
            act(EnterZone(51))
            val check = CheckZone(requireNotNull(member().entrance), true)
            act(ExitZone)
            assertEquals(
                Outcome.REJECTED,
                session.send(PlayerInput(member(), check)).outcome
            )
            act(EnterZone(0))
            entrance = false
            act(CheckZone(requireNotNull(member().entrance), true))
            assertEquals(PlayerState.HUB, member().state)
            entrance = true
            act(EnterZone(1))
            act(CheckZone(requireNotNull(member().entrance), true))
            assertEquals(Outcome.STALE, session.send(before).outcome)
            val previous = session.snapshot().session()
            coordinator.start(mode)
            assertEquals(Outcome.STALE, session.send(before).outcome)
            coordinator.end(previous)
            assertEquals(PlayerState.HUB, member().state)
            coordinator.reload(listOf(player, other)) { settings(0) }
            assertEquals(2, roster.members.size)
            act(Join(JoinSource.HUB_REQUEST))
            act(Leave)
            assertNull(member().participation)
            coordinator.end(roster.session())
            assertNull(sessions.active())
            assertEquals(2, returned.size)
        }

    @Test
    fun disabledCountdownAndZeroWaitRespectSynchronousAndNextTickBranches() =
        scenario {
            start()
            countdown = false
            for (fallback in DisabledRespawn.entries) {
                coordinator.reload(listOf(player)) { settings(fallback = fallback) }
                die()
                when (fallback) {
                    DisabledRespawn.HUB -> {
                        assertEquals(PlayerState.HUB, member().state)
                        act(Join(JoinSource.HUB_REQUEST))
                    }

                    DisabledRespawn.SPECTATE -> {
                        assertEquals(arena.copy(y = 108.0), member().deferred?.point)
                        act(CompleteRespawn)
                        assertEquals(PlayerState.SPECTATE, member().state)
                        act(Leave)
                        act(Join(JoinSource.HUB_REQUEST))
                    }

                    DisabledRespawn.IMMEDIATE_RESPAWN -> {
                        assertEquals(arena, member().deferred?.point)
                        act(CompleteRespawn)
                    }
                }
            }
            countdown = true
            decision = Respawn.Countdown(0)
            die()
            val completion = PlayerInput(member(), CompleteRespawn)
            act(CompleteRespawn)
            assertEquals(
                Outcome.REJECTED,
                session.send(completion).outcome
            )
            assertEquals(
                PlayerState.IN_GAME,
                member().state
            )
            decision = Respawn.Spectate()
            die()
            runCurrent()
            assertEquals(PlayerState.SPECTATE, member().state)
            assertTrue(effects.filterIsInstance<PlayerEffect>().any {
                it.presentation == Presentation.Transfer(death)
            })
        }

    @Test
    fun recentEnvironmentalKillsUseInclusiveExpiryAndForgetDepartedAttackers() =
        scenario {
            start()
            coordinator.login(other)
            act(Join(JoinSource.HUB_REQUEST), other)
            val killer = requireNotNull(member(other).participation)
            act(Damage(killer, false))
            repeat(30) { session.send(LogicalStep()) }
            act(Damage(null, true))
            die()
            assertEquals(1, roster.combat.streak(killer))
            repeat(2) { session.send(LogicalStep()) }
            act(Damage(killer, false))
            repeat(31) { session.send(LogicalStep()) }
            die()
            assertEquals(1, roster.combat.streak(killer))
            repeat(28) { session.send(LogicalStep()) }
            assertEquals(0, roster.combat.streak(killer))
            act(Damage(killer, false))
            coordinator.disconnect(member(other).connection, Departure.QUIT)
            assertNull(roster.combat.attacker(requireNotNull(member().participation)))
            val late = PlayerInput(member(), Damage(killer, false))
            assertEquals(Outcome.REJECTED, session.send(late).outcome)
        }

    @Test
    fun spectatorJoinUsesTheArenaWhileRespawnToHubRetainsMembership() =
        scenario {
            request = Destination.Spectate()
            start()
            runCurrent()
            fun transfers() = effects.filterIsInstance<PlayerEffect>()
                    .mapNotNull { (it.presentation as? Presentation.Transfer)?.point }

            assertEquals(arena.copy(y = 108.0), transfers().last())
            act(Leave)
            val point = arena.copy(x = 12.0)
            request = Destination.Spectate(point)
            act(Join(JoinSource.HUB_REQUEST))
            runCurrent()
            assertEquals(point, transfers().last())
            act(Leave)
            request = Destination.Game
            act(Join(JoinSource.HUB_REQUEST))
            val token = requireNotNull(member().participation)
            decision = Respawn.Hub
            act(Death())
            val stale = PlayerInput(member(), ObservedRespawn)
            act(RespawnAt(roster.respawnPlan(member())))
            assertEquals(
                Outcome.REJECTED,
                session.send(stale).outcome
            )
            assertEquals(PlayerState.HUB, member().state)
            assertEquals(token, member().participation)
            act(Join(JoinSource.HUB_REQUEST))
            coordinator.reload(listOf(player)) { settings(0) }
            val leave = PlayerInput(member(), Leave)
            runCurrent()
            effects.clear()
            assertEquals(
                Outcome.ACCEPTED,
                session.send(leave, token).outcome
            )
            runCurrent()
            assertEquals(listOf(hub), transfers())
            assertNull(member().participation)
        }

    @Test
    fun reloadRestoresOnlyLobbyKitsAndTeammatesRequireLivingParticipation() =
        scenario {
            coordinator.start(mode)
            coordinator.login(player)
            act(SelectTeam(teams.first()))
            act(Join(JoinSource.HUB_REQUEST))
            runCurrent()
            effects.clear()
            coordinator.reload(listOf(player, other)) { settings(0) }
            runCurrent()
            fun presentations() = effects.filterIsInstance<PlayerEffect>().map { it.presentation }
            assertEquals(listOf(Presentation.Refresh(Kit.HUB)), presentations())
            act(SelectTeam(teams.first()), other)
            act(Join(JoinSource.HUB_REQUEST), other)
            val moved = arena.copy(x = arena.x + 0.25)
            val previous = roster
            connections.recordPosition(previous.session(), member(other), arena.copy(x = 100.0))
            connections.recordPosition(previous.session(), member(other), moved)
            assertSame(previous, roster)
            assertEquals(Outcome.ACCEPTED, session.send(LogicalStep()).outcome)
            assertEquals(moved, roster.teammate(member()))
            assertEquals(arena, previous.teammate(member()))
            act(Death(), other)
            assertNull(roster.teammate(member()))
            act(ObservedRespawn, other)
            runCurrent()
            effects.clear()
            coordinator.reload(listOf(player, other)) { settings(0) }
            runCurrent()
            assertEquals(listOf(Presentation.Refresh(Kit.DEATH)), presentations())
            coordinator.start(mode)
            act(Join(JoinSource.HUB_REQUEST))
            act(Leave)
            assertNull(member().participation)
        }

    @Test
    fun replacementWaitsForFailedReloadToRestoreThePreviousSettings() =
        scenario {
            start()
            val previous = session
            val resumeRollback = CompletableDeferred<Unit>()
            val failure = IllegalArgumentException("Invalid settings")
            val reload = async {
                runCatching {
                    coordinator.reload(
                        online = emptyList(),
                        prepare = { throw failure },
                        rollback = { resumeRollback.await() },
                    ) { error("Rejected settings must never be reused") }
                }
            }
            runCurrent()
            val replacement = async { coordinator.start(mode) }
            runCurrent()
            assertSame(previous, session)
            assertFalse(replacement.isCompleted)
            resumeRollback.complete(Unit)
            assertSame(failure, reload.await().exceptionOrNull())
            assertNotSame(previous, replacement.await())
        }

    @Test
    fun abilityReloadReplacesRulesWithoutRefreshingLobbyKits() =
        scenario {
            coordinator.start(mode)
            coordinator.login(player)
            runCurrent()
            effects.clear()
            val before = roster
            val id = CoreAbilities.KILL_STREAK
            coordinator.updateAbilities({ emptyMap() }, DisabledRespawn.HUB)
            val disabled = roster
            coordinator.updateAbilities(
                { mapOf(id to AbilityRule(AbilityDecision.ALLOW)) },
                before.settings.disabledRespawn,
            )
            runCurrent()

            assertEquals(AbilityDecision.ALLOW, before.settings.ability(id, null))
            assertEquals(DisabledRespawn.HUB, disabled.settings.disabledRespawn)
            assertEquals(AbilityDecision.DENY, disabled.settings.ability(id, null))
            assertEquals(AbilityDecision.ALLOW, roster.settings.ability(id, null))
            assertEquals(before.members, roster.members)
            assertTrue(effects.isEmpty())
        }

    @Test
    fun configurationDenialWinsOverModePermissionUntilReload() =
        scenario {
            start()
            coordinator.reload(listOf(player)) {
                settings(0, DisabledRespawn.HUB, AbilityDecision.DENY)
            }
            die()
            assertEquals(PlayerState.HUB, member().state)
            coordinator.reload(listOf(player)) { settings() }
            act(Join(JoinSource.HUB_REQUEST))
            die()
            assertEquals(PlayerState.RESPAWN, member().state)
        }

    @Test
    fun deathUsesThePlatformKillerOnlyWhenThereIsNoSelfAttribution() =
        scenario {
            start()
            coordinator.login(other)
            act(Join(JoinSource.HUB_REQUEST), other)
            val killer = requireNotNull(member(other).participation)
            act(Death(killer, StandardDeathCauses.FALL))
            act(ObservedRespawn)
            repeat(2) { session.send(LogicalStep()) }
            act(Damage(member().participation, false))
            act(Death(killer))
            runCurrent()
            val results = effects.filterIsInstance<DeathResult>()
            assertEquals(listOf(killer, null), results.map { it.killer })
            assertEquals(StandardDeathCauses.FALL, results.first().cause)
            assertEquals(DeathMessageLabel.SUICIDE, results.last().label)
        }

    @Test
    fun disabledStreaksRetainEnvironmentalCauseAndFriendlyAttacker() =
        scenario {
            start()
            coordinator.login(other)
            act(Join(JoinSource.HUB_REQUEST), other)
            val killer = requireNotNull(member(other).participation)
            streaks = false
            act(Damage(killer, false, friendlyFire = true))
            act(Damage(null, true, StandardDeathCauses.FALL))
            die()
            runCurrent()
            val result = effects.filterIsInstance<DeathResult>().single()
            assertEquals(DeathMessageLabel.KILL, result.label)
            assertEquals(killer, result.killer)
            assertTrue(result.friendlyFire)
            assertEquals(StandardDeathCauses.FALL, result.cause)
            assertEquals(0, roster.combat.streak(killer))
        }

    @Test
    fun sessionFailureAndShutdownDiscardPendingWork() =
        scenario {
            start()
            act(Leave)
            val connection = member().connection
            val old = session
            runCatching { old.send(Crash) }.onFailure {
                if (it is CancellationException) {
                    ensureActive()
                }
            }
            runCurrent()
            assertNull(sessions.active())
            assertTrue(connections.current(connection))
            coordinator.start(mode)
            assertNull(member().leave)
            coordinator.close()
            assertFalse(connections.current(connection))
            assertEquals(listOf(Departure.SHUTDOWN), retired)
        }

}
