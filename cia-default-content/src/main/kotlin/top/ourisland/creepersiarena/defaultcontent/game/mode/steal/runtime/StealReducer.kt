package top.ourisland.creepersiarena.defaultcontent.game.mode.steal.runtime

import top.ourisland.creepersiarena.defaultcontent.game.mode.steal.config.StealModeConfig
import top.ourisland.creepersiarena.defaultcontent.game.mode.steal.model.StealTeam
import top.ourisland.creepersiarena.defaultcontent.game.mode.steal.model.StealTeam.BLUE
import top.ourisland.creepersiarena.defaultcontent.game.mode.steal.model.StealTeam.RED
import top.ourisland.creepersiarena.defaultcontent.game.mode.steal.runtime.StealEffect.*
import top.ourisland.creepersiarena.defaultcontent.game.mode.steal.runtime.StealRoundReason.*
import kotlin.math.roundToInt

internal class StealReducer(
    private val config: StealModeConfig,
    physicalTargets: Int,
    private val tourPoints: Int
) {

    val target =
        if (physicalTargets > 0)
            minOf(config.targetMineCount, physicalTargets)
        else
            config.targetMineCount

    fun reduce(state: StealState, command: StealCommand): StealTransition =
        when (command) {
            is StealCommand.Tick ->
                Step(state, command).advance()

            is StealCommand.Death ->
                if (state.canPlay(command.player))
                    StealTransition(state.copy(players = state.players.death(command.player)))
                else
                    StealTransition(state)

            is StealCommand.Leave ->
                StealTransition(state.copy(players = state.players.leave(command.player)))

            StealCommand.Stop ->
                StealTransition(StealState(), listOf(HideBars))
        }

    private inner class Step(
        private var state: StealState,
        private val tick: StealCommand.Tick
    ) {

        private val effects = mutableListOf<StealEffect>()

        fun advance(): StealTransition {
            if (Feature.SYNC_BARRIERS !in tick.features)
                effects += Barriers(false)

            when (val stage = state.stage) {
                Stage.Lobby, is Stage.Countdown -> waitForPlayers(stage)
                is Stage.Tour -> tour(stage)
                is Stage.Selection -> select(stage)
                is Stage.Playing -> play(stage)
                is Stage.Intermission -> celebrate(stage)
                is Stage.Final -> celebrate(stage)
            }

            return StealTransition(state, effects)
        }

        private fun bar(stage: Stage.Active, feature: Feature) {
            effects += Bar(
                stage,
                feature in tick.features,
                tick.mined
            )
        }

        private fun waitForPlayers(stage: Stage) {
            val lobby = requireNotNull(tick.waiting)
            val required = config.requiredReadyPlayers(lobby.population)
            effects += WaitingUi(
                lobby.ready,
                required,
                stage.remaining,
                Feature.WAITING_BAR in tick.features
            )
            if (lobby.population == 0 || lobby.ready < required) {
                if (stage is Stage.Countdown) effects += CancelCountdown
                state = StealState()
                return
            }
            if (stage == Stage.Lobby) {
                state = state.copy(stage = Stage.Countdown(config.startCountdownSeconds))
                effects += StartCountdown
                return
            }
            effects += Hat
            if (stage.remaining > 1) {
                state = state.copy(stage = Stage.Countdown(stage.remaining - 1))
                return
            }

            val players = Participants.balance(lobby.requests, lobby.seed)
            state = StealState(Stage.Tour(config.spectatorTourSeconds), players)
            effects += LockTeams
            effects += ResetOre
            effects += Barriers(false)
            if (Feature.TOUR in tick.features)
                effects += Spectate
            else {
                effects += Objective
                chooseJobs()
            }
        }

        private fun tour(stage: Stage.Tour) {
            bar(stage, Feature.TOUR)
            var next = stage.next

            if (Feature.TOUR in tick.features && next < tourPoints) {
                val total = config.spectatorTourSeconds
                val trigger = (next * total.toFloat() / tourPoints).roundToInt()

                if (total - stage.remaining >= trigger)
                    effects += Visit(next++)
            }

            if (stage.remaining > 1) {
                state = state.copy(stage = Stage.Tour(stage.remaining - 1, next))
            } else {
                effects += Objective
                chooseJobs()
            }
        }

        private fun chooseJobs() {
            if (state.players.teams.isEmpty())
                return finish(RED)

            state = state.copy(
                stage = Stage.Selection(config.chooseJobSeconds),
                players = Participants(state.players.teams),
                score = state.score.copy(round = state.score.round + 1)
            )
            effects += ResetOre
            effects += Barriers(Feature.BARRIERS in tick.features)

            if (Feature.SELECTION in tick.features)
                effects += SelectJobs
            else
                startRound()
        }

        private fun select(stage: Stage.Selection) {
            bar(stage, Feature.SELECTION)
            if (stage.remaining <= 1)
                startRound()
            else
                state = state.copy(stage = Stage.Selection(stage.remaining - 1))
        }

        private fun startRound() {
            effects += Barriers(false)
            state = state.copy(stage = Stage.Playing(config.timePerRoundSeconds))
            effects += StartRound
        }

        private fun play(stage: Stage.Playing) {
            bar(stage, Feature.ROUND_BAR)
            if (tick.mined >= target)
                return result(BLUE_MINED)
            state.players.elimination()?.let { return result(it) }

            val remaining = stage.remaining - 1
            val total = config.timePerRoundSeconds

            if (remaining == total - 30 || remaining == maxOf(1, total * 5 / 12))
                effects += Warn(remaining)

            if (remaining <= 0)
                result(RED_TIMEOUT)
            else
                state = state.copy(stage = Stage.Playing(remaining))
        }

        private fun result(reason: StealRoundReason) {
            if (tick.pending) return
            val winner = when (reason) {
                BLUE_MINED,
                RED_ELIMINATED,
                RED_LEFT -> BLUE

                RED_TIMEOUT,
                BLUE_ELIMINATED,
                BOTH_ELIMINATED,
                BLUE_LEFT,
                NO_PARTICIPANTS -> RED
            }

            val score = state.score.win(winner)
            state = state.copy(score = score)
            effects += Result(reason, winner)
            if (score.wins(winner) >= config.scoreToWin || score.round >= config.totalRound)
                return finish(winner)

            state = state.copy(stage = Stage.Intermission(config.roundCelebrationSeconds))
            effects += Growl
        }

        private fun finish(winner: StealTeam) {
            effects += Barriers(false)
            state = state.copy(stage = Stage.Final(config.gameEndCelebrationSeconds, winner))
            effects += Victory(winner)
        }

        private fun celebrate(stage: Stage.Active) {
            bar(stage, Feature.CELEBRATION_BAR)
            if (Feature.FIREWORKS in tick.features)
                effects += Fireworks(state.players)

            if (stage.remaining > 1) {
                val remaining = stage.remaining - 1
                val next =
                    if (stage is Stage.Final)
                        Stage.Final(remaining, stage.winner)
                    else
                        Stage.Intermission(remaining)
                state = state.copy(stage = next)
                return
            }

            if (stage is Stage.Final) {
                effects += Barriers(false)
                effects += Cleanup
                effects += HideBars
                effects += ReturnToHub
                state = StealState()
            } else {
                effects += HideBars
                effects += Barriers(false)
                when (state.players.absent()) {
                    null -> chooseJobs()
                    RED_LEFT -> finish(BLUE)
                    else -> finish(RED)
                }
            }
        }

    }

}
