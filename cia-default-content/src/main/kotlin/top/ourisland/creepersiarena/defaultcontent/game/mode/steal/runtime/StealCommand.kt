@file:Suppress("RemoveRedundantQualifierName")

package top.ourisland.creepersiarena.defaultcontent.game.mode.steal.runtime

import top.ourisland.creepersiarena.defaultcontent.game.mode.steal.model.StealTeam
import top.ourisland.creepersiarena.game.api.GameCommand
import top.ourisland.creepersiarena.game.api.GameEffect
import java.util.*

internal enum class Feature {

    WAITING_BAR,
    TOUR,
    SELECTION,
    ROUND_BAR,
    CELEBRATION_BAR,
    FIREWORKS,
    BARRIERS,
    SYNC_BARRIERS

}

internal class Waiting(
    val population: Int,
    val ready: Int,
    requests: Map<UUID, StealTeam?>,
    val seed: Long
) {

    val requests: Map<UUID, StealTeam?> =
        Collections.unmodifiableMap(LinkedHashMap(requests))

}

internal sealed interface StealCommand : GameCommand {

    data class Death(val player: UUID) : StealCommand
    data class Leave(val player: UUID) : StealCommand
    data object Stop : StealCommand

    class Tick(
        features: Collection<Feature>,
        val waiting: Waiting? = null,
        val mined: Int = 0,
        val pending: Boolean = false
    ) : StealCommand {

        val features: Set<Feature> = java.util.Set.copyOf(features)

    }

}

internal sealed interface StealEffect : GameEffect {

    data class WaitingUi(
        val ready: Int,
        val required: Int,
        val seconds: Int,
        val visible: Boolean
    ) : StealEffect

    data class Bar(
        val stage: Stage.Active,
        val visible: Boolean,
        val mined: Int
    ) : StealEffect

    data class Barriers(val enabled: Boolean) : StealEffect
    data object StartCountdown : StealEffect
    data object CancelCountdown : StealEffect
    data object Hat : StealEffect
    data object LockTeams : StealEffect
    data object ResetOre : StealEffect
    data object Spectate : StealEffect
    data class Visit(val index: Int) : StealEffect
    data object Objective : StealEffect
    data object SelectJobs : StealEffect
    data object StartRound : StealEffect
    data class Warn(val remaining: Int) : StealEffect

    data class Result(
        val reason: StealRoundReason,
        val winner: StealTeam
    ) : StealEffect

    data object Growl : StealEffect
    data class Victory(val winner: StealTeam) : StealEffect
    class Fireworks(val players: Participants) : StealEffect
    data object HideBars : StealEffect
    data object Cleanup : StealEffect
    data object ReturnToHub : StealEffect

}

internal class StealTransition(
    val state: StealState,
    effects: List<StealEffect> = emptyList()
) {

    val effects: List<StealEffect> = java.util.List.copyOf(effects)

}
