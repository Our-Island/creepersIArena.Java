package top.ourisland.creepersiarena.defaultcontent.game.mode.battle

import top.ourisland.creepersiarena.api.game.team.TeamId
import top.ourisland.creepersiarena.defaultcontent.game.mode.battle.config.BattleModeConfig
import top.ourisland.creepersiarena.game.api.*
import java.util.*

internal class BattleScoring(
    private val session: GameSessionId,
    config: BattleModeConfig,
) : GameSessionLogic<BattleScoring.State> {

    private val reducer = BattleReducer(config)

    data class Join(val token: Participation, val team: TeamId?) : GameCommand

    data object Leave : GameCommand

    data class Kill(val victim: Participation) : GameCommand

    data class Participant(val token: Participation, val team: TeamId?)

    data class State(
        val fighters: Map<PlayerId, Participant> = emptyMap(),
        val score: BattleScore = BattleScore(),
    ) : GameState

    class View(
        val score: BattleScore,
        session: SessionSnapshot,
    ) : ParticipantSnapshot by session

    private val phase = PhaseInstanceId(UUID.randomUUID())

    override fun initialState() =
        State()

    override fun reduce(state: State, input: Envelope): Transition<State> {
        val fighters = state.fighters
        val token = input.participation
        val next = when (val command = input.command) {
            is Join -> {
                val player = command.token.player
                if (token == null && player !in fighters) {
                    val fighter = Participant(command.token, command.team)
                    state.copy(fighters = fighters + (player to fighter))
                } else null
            }

            Leave -> if (token != null && fighters[token.player]?.token == token) {
                state.copy(fighters = fighters - token.player)
            } else null

            is Kill -> token?.let { kill(state, it, command.victim) }
            else -> null
        }

        return Transition(next ?: state, emptyList(), next != null)
    }

    private fun kill(state: State, killer: Participation, victim: Participation): State? {
        if (killer.player == victim.player) return null

        val attacker = state.fighters[killer.player] ?: return null
        val target = state.fighters[victim.player] ?: return null
        if (attacker.token != killer || target.token != victim) return null

        val command = BattleCommand.Kill(
            Fighter(killer.player.value, attacker.team),
            Fighter(victim.player.value, target.team),
            state.fighters.size
        )
        val result = reducer.reduce(BattleState(state.score), command)
        return if (result.accepted) state.copy(score = result.state.score) else null
    }

    override fun snapshot(state: State, revision: Long): View {
        val players = state.fighters.mapValues { (_, fighter) ->
            PlayerSnapshot(fighter.token, PlayerState.IN_GAME)
        }

        return View(state.score, SessionSnapshot(session, revision, phase, players))
    }

}
