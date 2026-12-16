package top.ourisland.creepersiarena.defaultcontent.game.mode.steal.rules

import top.ourisland.creepersiarena.defaultcontent.game.mode.steal.rules.StealTeam.BLUE
import top.ourisland.creepersiarena.defaultcontent.game.mode.steal.rules.StealTeam.RED
import top.ourisland.creepersiarena.game.api.GameState
import java.util.*
import kotlin.random.Random

internal sealed class Stage(
    val phase: StealPhase,
    val remaining: Int
) {

    data object Lobby : Stage(
        StealPhase.LOBBY,
        0
    )

    class Countdown(seconds: Int) : Stage(
        StealPhase.START_COUNTDOWN,
        seconds
    )

    sealed class Active(
        phase: StealPhase,
        seconds: Int
    ) : Stage(phase, seconds)

    class Tour(
        seconds: Int,
        val next: Int = 0
    ) : Active(
        StealPhase.SPECTATOR_TOUR,
        seconds
    )

    class Selection(seconds: Int) : Active(
        StealPhase.CHOOSE_JOB,
        seconds
    )

    class Playing(seconds: Int) : Active(
        StealPhase.ROUND_PLAYING,
        seconds
    )

    class Intermission(seconds: Int) : Active(
        StealPhase.ROUND_CELEBRATION,
        seconds
    )

    class Final(
        seconds: Int,
        val winner: StealTeam
    ) : Active(
        StealPhase.GAME_END_CELEBRATION,
        seconds
    )

}

internal class Participants(
    teams: Map<UUID, StealTeam> = emptyMap(),
    alive: Set<UUID> = teams.keys
) {

    val teams: Map<UUID, StealTeam> = Collections.unmodifiableMap(LinkedHashMap(teams))
    val alive: Set<UUID> = @Suppress("RemoveRedundantQualifierName") java.util.Set.copyOf(alive)

    fun leave(id: UUID) =
        Participants(teams - id, alive - id)

    fun death(id: UUID) =
        Participants(teams, alive - id)

    fun absent(): StealRoundReason? =
        when {
            teams.isEmpty() -> StealRoundReason.NO_PARTICIPANTS
            RED !in teams.values -> StealRoundReason.RED_LEFT
            BLUE !in teams.values -> StealRoundReason.BLUE_LEFT
            else -> null
        }

    fun elimination(): StealRoundReason? =
        absent() ?: when {
            alive.isEmpty() -> StealRoundReason.BOTH_ELIMINATED
            alive.none { teams[it] == RED } -> StealRoundReason.RED_ELIMINATED
            alive.none { teams[it] == BLUE } -> StealRoundReason.BLUE_ELIMINATED
            else -> null
        }

    companion object {

        fun balance(requests: Map<UUID, StealTeam?>, seed: Long): Participants {
            val red = requests.filterValues { it == RED }.keys.toMutableList()
            val blue = requests.filterValues { it == BLUE }.keys.toMutableList()
            val random = Random(seed)

            requests
                    .filterValues { it == null }.keys
                    .sorted()
                    .forEach {
                        if (red.size < blue.size || red.size == blue.size && random.nextBoolean())
                            red += it
                        else
                            blue += it
                    }

            while (red.size > blue.size + 1)
                blue += red.removeLast()
            while (blue.size > red.size + 1)
                red += blue.removeLast()

            val assignments = red.associateWith { RED } + blue.associateWith { BLUE }
            return Participants(requests.keys.associateWith(assignments::getValue))
        }

    }

}

internal data class Score(
    val round: Int = 0,
    val red: Int = 0,
    val blue: Int = 0
) {

    fun win(team: StealTeam) =
        when (team) {
            RED -> copy(red = red + 1)
            BLUE -> copy(blue = blue + 1)
        }

    fun wins(team: StealTeam) =
        when (team) {
            RED -> red
            BLUE -> blue
        }

}

internal data class StealState(
    val stage: Stage = Stage.Lobby,
    val players: Participants = Participants(),
    val score: Score = Score()
) : GameState {

    val phase
        get() = stage.phase

    val waiting
        get() = stage is Stage.Lobby || stage is Stage.Countdown

    fun canPlay(id: UUID) =
        stage is Stage.Playing && id in players.alive

    fun cancelPvp(attacker: UUID, victim: UUID): Boolean {
        if (stage !is Stage.Playing) return true
        val source = players.teams[attacker] ?: return true
        val target = players.teams[victim] ?: return true
        return source == target
    }

}
