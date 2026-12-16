package top.ourisland.creepersiarena.defaultcontent.game.mode.battle.rules

import top.ourisland.creepersiarena.api.game.team.TeamId
import top.ourisland.creepersiarena.defaultcontent.game.mode.battle.config.BattleModeConfig
import top.ourisland.creepersiarena.game.api.*
import java.util.*

internal data class BattleState(
    val arena: ArenaId,
    val score: BattleScore = BattleScore(),
    val announced: Boolean = false,
    val rotating: Boolean = false,
    val phase: PhaseInstanceId = PhaseInstanceId(UUID.randomUUID()),
) : GameState

internal data class Fighter(
    val id: UUID,
    val team: TeamId?
)

internal sealed interface BattleCommand : GameCommand {

    data class Kill(
        val killer: Fighter?,
        val victim: Fighter?,
        val population: Int
    ) : BattleCommand

    data class Tick(
        val bar: Boolean,
        val rotate: Boolean
    ) : BattleCommand

    data object Stop : BattleCommand

}

internal sealed interface BattleEffect : GameEffect {

    data class Feedback(
        val player: UUID,
        val progress: Int
    ) : BattleEffect

    sealed interface Display : BattleEffect

    data object ShowBar : Display
    data object HideBar : Display
    data object Announce : Display
    data object Result : Display
    data object ReturnToHub : BattleEffect
    data object Rotate : BattleEffect

}

internal class BattleTransition(
    val state: BattleState,
    val effects: List<BattleEffect>,
    val accepted: Boolean
)

internal class BattleReducer(private val config: BattleModeConfig) {

    fun reduce(state: BattleState, command: BattleCommand): BattleTransition =
        when (command) {
            is BattleCommand.Kill ->
                credit(state, command)

            is BattleCommand.Tick ->
                advance(state, command)

            BattleCommand.Stop ->
                BattleTransition(state, listOf(BattleEffect.HideBar), true)
        }

    private fun credit(state: BattleState, kill: BattleCommand.Kill): BattleTransition {
        val killer = kill.killer
        val victim = kill.victim

        if (killer == null || victim == null || killer.id == victim.id)
            return BattleTransition(state, emptyList(), false)

        val team = BattleScore.creditedTeam(killer.team, victim.team, config.maxTeam)
            ?: return BattleTransition(state, emptyList(), false)
        val points = config.killProgressForPopulation(kill.population)
        val score = state.score.recordKill(team, points, config.mapProgressTarget)
        val feedback = BattleEffect.Feedback(killer.id, score.progress)
        return BattleTransition(state.copy(score = score), listOf(feedback), true)
    }

    private fun advance(state: BattleState, tick: BattleCommand.Tick): BattleTransition {
        if (state.rotating)
            return BattleTransition(state, emptyList(), false)

        val bar = if (tick.bar) BattleEffect.ShowBar else BattleEffect.HideBar
        if (state.score.progress < config.mapProgressTarget)
            return BattleTransition(state, listOf(bar), true)

        if (!tick.rotate) {
            val effects = when {
                state.announced -> listOf(bar)
                else -> listOf(bar, BattleEffect.Announce)
            }
            return BattleTransition(state.copy(announced = true), effects, true)
        }

        return BattleTransition(
            state.copy(rotating = true),
            listOf(
                bar,
                BattleEffect.HideBar,
                BattleEffect.Result,
                BattleEffect.ReturnToHub,
                BattleEffect.Rotate
            ),
            true
        )
    }

}
