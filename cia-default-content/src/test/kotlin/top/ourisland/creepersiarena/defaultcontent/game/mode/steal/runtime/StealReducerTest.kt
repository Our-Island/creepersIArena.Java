package top.ourisland.creepersiarena.defaultcontent.game.mode.steal.runtime

import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test
import top.ourisland.creepersiarena.defaultcontent.game.mode.steal.config.StealModeConfig
import top.ourisland.creepersiarena.defaultcontent.game.mode.steal.model.StealTeam.BLUE
import top.ourisland.creepersiarena.defaultcontent.game.mode.steal.model.StealTeam.RED
import top.ourisland.creepersiarena.defaultcontent.game.mode.steal.runtime.StealCommand.*
import top.ourisland.creepersiarena.defaultcontent.game.mode.steal.runtime.StealEffect.*
import top.ourisland.creepersiarena.defaultcontent.game.mode.steal.runtime.StealRoundReason.*
import top.ourisland.creepersiarena.defaultcontent.game.mode.steal.runtime.mining.MiningRound
import top.ourisland.creepersiarena.defaultcontent.game.mode.steal.runtime.mining.Ore
import java.util.*

class StealReducerTest {

    private val red = UUID.randomUUID()
    private val blue = UUID.randomUUID()
    private val teams = mapOf(red to RED, blue to BLUE)
    private val config = StealModeConfig(2, true, 1, 2, 1, 2, 1, 10, 2, 1, 1, 3, false, false)
    private val reducer = StealReducer(config, 2, 2)
    private val ready = Waiting(2, 2, teams, 42)
    private val tick = Tick(Feature.entries, ready)
    private val playing = StealState(Stage.Playing(1), Participants(teams), Score(round = 1))

    @Test
    fun onlyAReadyPopulationStartsTheFullCountdown() {
        val defaults = StealModeConfig.from(null)
        val mode = StealReducer(defaults, 0, 0)
        assertEquals(10, mode.target)
        for (population in 0..11) {
            val threshold = defaults.requiredReadyPlayers(population)
            for (count in 0..population) {
                val lobby = Waiting(population, count, emptyMap(), 0)
                val start = mode.reduce(StealState(), Tick(emptySet(), lobby))
                assertEquals(count >= threshold, StartCountdown in start.effects)
                assertEquals(if (count >= threshold) 15 else 0, start.state.stage.remaining)
            }
        }
        var state = mode.reduce(StealState(), tick).state
        for (seconds in 15 downTo 1) {
            val next = mode.reduce(state, tick)
            assertEquals(WaitingUi(2, 2, seconds, true), next.effects.first())
            assertTrue(Hat in next.effects)
            state = next.state
        }
        assertTrue(state.stage is Stage.Tour)
        repeat(11) {
            val next = mode.reduce(state, tick)
            assertTrue(next.effects.none { effect -> effect is Visit })
            state = next.state
        }
        assertEquals(10, state.stage.remaining)
        repeat(10) { state = mode.reduce(state, tick).state }
        assertTrue(state.stage is Stage.Playing)
        val warnings = mutableListOf<Int>()
        repeat(180) {
            val next = mode.reduce(state, tick)
            warnings += next.effects.filterIsInstance<Warn>().map(Warn::remaining)
            state = next.state
        }
        assertEquals(listOf(150, 75), warnings)
        assertEquals(Score(1, 1, 0), state.score)
        assertEquals(5, state.stage.remaining)
    }

    @Test
    fun teamLockRebalancesFromTheEndAndUsesStableRandomTieBreaks() {
        val ids = List(6) { UUID(0, it.toLong()) }
        val requests = ids.associateWith { RED }
        val balanced = Participants.balance(requests, 3)
        assertEquals(ids.take(3), balanced.teams.filterValues { it == RED }.keys.toList())
        val shuffled = Participants.balance(ids.reversed().associateWith { null }, 4)
        assertEquals(Participants.balance(ids.associateWith { null }, 4).teams, shuffled.teams)
        assertEquals(3, shuffled.teams.values.count { it == RED })
    }

    @Test
    fun aDisabledFeatureHidesItsBarWithoutSkippingAnActiveTimer() {
        val off = Tick(emptySet())
        val mode = StealReducer(StealModeConfig.from(null), 2, 2)
        for (stage in listOf(
            Stage.Tour(2), Stage.Selection(2), Stage.Playing(2),
            Stage.Intermission(2), Stage.Final(2, BLUE)
        )) {
            val next = mode.reduce(playing.copy(stage = stage), off)
            assertEquals(1, next.state.stage.remaining)
            assertEquals(listOf(Barriers(false), Bar(stage, false, 0)), next.effects)
        }
    }

    @Test
    fun eliminationAndDepartureReasonsBreakTiesInTheRecordedOrder() {
        val roster = playing.players
        val cases = listOf(
            roster.death(red) to Result(RED_ELIMINATED, BLUE),
            roster.death(blue) to Result(BLUE_ELIMINATED, RED),
            roster.death(blue).death(red) to Result(BOTH_ELIMINATED, RED),
            roster.leave(red) to Result(RED_LEFT, BLUE),
            roster.leave(blue) to Result(BLUE_LEFT, RED),
            Participants() to Result(NO_PARTICIPANTS, RED)
        )
        for ((players, result) in cases) {
            val next = reducer.reduce(playing.copy(players = players), tick)
            assertTrue(result in next.effects)
            assertEquals(1, next.state.score.wins(result.winner))
        }
    }

    @Test
    fun countdownCancelsWhenPopulationRaisesTheThreshold() {
        val countdown = reducer.reduce(StealState(), tick).state
        val short = Waiting(3, 2, teams, 42)
        val cancelled = reducer.reduce(countdown, Tick(Feature.entries, short))
        assertTrue(CancelCountdown in cancelled.effects)
        assertSame(Stage.Lobby, cancelled.state.stage)
        assertTrue(cancelled.state.players.teams.isEmpty())
    }

    @Test
    fun tourRunsOnceAndLastRoundWinnerBreaksTheTieBeforeCleanup() {
        var state = StealState()
        fun step(command: Tick = tick): List<StealEffect> {
            val transition = reducer.reduce(state, command)
            state = transition.state
            return transition.effects
        }

        assertTrue(StartCountdown in step())
        assertTrue(Spectate in step())
        assertEquals(teams, state.players.teams)
        assertTrue(state.cancelPvp(red, blue))
        assertTrue(Visit(0) in step())
        assertEquals(
            listOf(Visit(1), Objective, ResetOre, Barriers(true), SelectJobs),
            step().takeLast(5)
        )
        assertTrue(StartRound in step())
        assertFalse(state.cancelPvp(red, blue))
        assertTrue(state.cancelPvp(red, UUID.randomUUID()))
        assertTrue(Result(RED_TIMEOUT, RED) in step())
        assertTrue(SelectJobs in step())
        assertTrue(StartRound in step())
        assertTrue(Victory(BLUE) in step(Tick(Feature.entries, mined = 2)))
        assertEquals(Score(2, 1, 1), state.score)
        assertEquals(listOf(Cleanup, HideBars, ReturnToHub), step().takeLast(3))
        assertSame(Stage.Lobby, state.stage)
        assertEquals(Score(), state.score)
        assertTrue(state.players.teams.isEmpty())
        assertTrue(state.players.alive.isEmpty())
    }

    @Test
    fun disablingTourAndSelectionStartsPlayImmediately() {
        val start = reducer.reduce(StealState(Stage.Countdown(1)), Tick(emptySet(), ready))
        assertTrue(start.state.canPlay(blue))
        assertTrue(StartRound in start.effects)
        val skipped = listOf(SelectJobs, Spectate, Barriers(true))
        assertTrue(start.effects.none { it in skipped })
        val stopped = reducer.reduce(start.state, Stop)
        assertSame(Stage.Lobby, stopped.state.stage)
        assertTrue(stopped.state.players.teams.isEmpty())
        assertEquals(Score(), stopped.state.score)
        assertEquals(listOf(HideBars), stopped.effects)
    }

    @Test
    fun eliminationsKeepTeamMembershipAndMiningWinsBeforeEliminationOrTimeout() {
        val dead = reducer.reduce(playing, Death(red)).state
        assertFalse(dead.canPlay(red))
        assertEquals(teams, dead.players.teams)
        assertTrue(playing.canPlay(red))
        val both = reducer.reduce(dead, Death(blue)).state
        val left = reducer.reduce(playing, Leave(red)).state
        assertFalse(red in left.players.teams)
        val pending = reducer.reduce(both, Tick(emptySet(), mined = 2, pending = true))
        assertSame(both, pending.state)
        val resolved = reducer.reduce(pending.state, Tick(emptySet(), mined = 2))
        assertTrue(Result(BLUE_MINED, BLUE) in resolved.effects)
    }

    @Test
    fun cooldownTicksUntilTargetClosesAdmissionAndLastWriteCompletes() {
        val round = MiningRound(config.mineCooldownSeconds)
        val miner = round.join(blue, true)
        val ore = Ore(UUID.randomUUID(), 1, 2, 3)
        (round.claim(miner, ore) as MiningRound.Claim).close()
        for (seconds in config.mineCooldownSeconds downTo 1) {
            assertEquals(MiningRound.Cooling(seconds), round.claim(miner, ore))
            round.advance(reducer.target, false)
        }
        val other = round.join(UUID.randomUUID(), true)
        (round.claim(miner, ore.copy(x = 2)) as MiningRound.Claim).use {
            assertEquals(
                MiningRound.Frame(2, true),
                round.advance(reducer.target, false)
            )
            assertSame(
                MiningRound.Ineligible,
                round.claim(other, ore.copy(x = 3))
            )
        }
        assertEquals(
            MiningRound.Frame(2, false),
            round.advance(reducer.target, false)
        )
    }

}
