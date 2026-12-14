package top.ourisland.creepersiarena.game.runtime.player

import top.ourisland.creepersiarena.api.game.death.DeathCauseId
import top.ourisland.creepersiarena.api.game.death.StandardDeathCauses
import top.ourisland.creepersiarena.api.game.mode.context.JoinSource
import top.ourisland.creepersiarena.api.game.team.TeamId
import top.ourisland.creepersiarena.api.job.JobId
import top.ourisland.creepersiarena.game.api.*
import top.ourisland.creepersiarena.game.api.player.*
import kotlin.math.ceil

sealed interface PlayerAction {

    data class Join(
        val source: JoinSource
    ) : PlayerAction

    data class SelectJob(
        val job: JobId
    ) : PlayerAction

    data class SelectTeam(
        val team: TeamId?
    ) : PlayerAction

    data object RefreshKit : PlayerAction

    data object ToggleReady : PlayerAction

    data object CycleTeam : PlayerAction

    data object NextPage : PlayerAction

    data object Leave : PlayerAction

    data object CancelLeave : PlayerAction

    data class EnterZone(
        val milliseconds: Long
    ) : PlayerAction {

        val ticks
            get() = ceil(milliseconds / 50.0).toLong().coerceAtLeast(1)

    }

    data object ExitZone : PlayerAction

    data class CheckZone(
        val token: CommandId,
        val inside: Boolean
    ) : PlayerAction

    data class Damage(
        val attacker: Participation?,
        val environmental: Boolean,
        val cause: DeathCauseId = StandardDeathCauses.GENERIC,
        val friendlyFire: Boolean = false
    ) : PlayerAction

    data class Death(
        val fallback: Participation? = null,
        val cause: DeathCauseId? = null
    ) : PlayerAction

    data class RespawnAt(
        val plan: RespawnPlan
    ) : PlayerAction

    data object ObservedRespawn : PlayerAction

    data object CompleteRespawn : PlayerAction

}

data class Login(
    val connection: Connection,
    val selection: LobbySelection,
    val restoring: Boolean = false,
    val awaitingHub: Boolean = false,
) : GameCommand

data class Disconnect(
    val connection: Connection,
    val reason: Departure
) : GameCommand

data class ReloadPlayers(
    val settings: PlayerSettings,
    val refreshKits: Boolean = true,
) : GameCommand

class LogicalStep(
    val observation: TickObservation? = null
) : GameCommand

data class PlayerInput(
    val connection: Connection,
    val operation: CommandId,
    val action: PlayerAction
) : GameCommand {

    constructor(
        member: Member,
        action: PlayerAction
    ) : this(
        member.connection,
        member.operation,
        action
    )

}

enum class Kit {

    HUB,
    ATTACHED_HUB,
    READY,
    DEATH,
    OBSERVED_DEATH,
    SELECTION

}

sealed interface Presentation {

    data class Transfer(
        val point: Point
    ) : Presentation

    data object Adventure : Presentation

    data object Spectator : Presentation

    data object EnterGame : Presentation

    data object AlreadyInHub : Presentation

    data class Refresh(
        val kit: Kit
    ) : Presentation

    data class LeaveCountdown(
        val deadline: Deadline
    ) : Presentation

    data class SaveJob(
        val job: JobId
    ) : Presentation

    data class CheckEntrance(
        val token: CommandId,
        val ticks: Long
    ) : Presentation

    data object AwaitRespawn : Presentation

    data object NextTick : Presentation

}

data class PlayerEffect(
    val session: GameSessionId,
    val connection: Connection,
    val operation: CommandId,
    val presentation: Presentation
) : GameEffect {

    internal val scheduled: Boolean
        get() = when (presentation) {
            is Presentation.CheckEntrance,
            Presentation.NextTick,
            Presentation.AwaitRespawn -> true

            else -> false
        }

    fun appliesTo(view: GameSnapshot): Boolean =
        when {
            view !is RosterSnapshot<*> || session != view.session() -> false
            else -> when (val member = view.members[connection.player]) {
                null -> false
                else -> when {
                    member.connection != connection ->
                        false

                    presentation is Presentation.SaveJob ->
                        member.job == presentation.job

                    member.operation != operation ->
                        false

                    presentation is Presentation.CheckEntrance ->
                        member.entrance == presentation.token

                    presentation is Presentation.LeaveCountdown ->
                        member.leave?.operation == presentation.deadline.operation

                    presentation == Presentation.AwaitRespawn ->
                        member.dead && member.deferred == null

                    presentation == Presentation.NextTick ->
                        member.deferred != null

                    else -> !member.dead
                }
            }
        }

}
