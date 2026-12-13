package top.ourisland.creepersiarena.game.api.player

import top.ourisland.creepersiarena.api.ability.AbilityDecision
import top.ourisland.creepersiarena.api.ability.AbilityId
import top.ourisland.creepersiarena.api.game.mode.context.JoinSource
import top.ourisland.creepersiarena.api.game.team.TeamId
import top.ourisland.creepersiarena.api.job.JobId
import top.ourisland.creepersiarena.game.api.*
import java.util.*

data class Connection(
    val player: PlayerId,
    val id: UUID
)

data class Point(
    val world: UUID,
    val x: Double,
    val y: Double,
    val z: Double,
    val yaw: Float = 0f,
    val pitch: Float = 0f
)

enum class DisabledRespawn {

    HUB,
    SPECTATE,
    IMMEDIATE_RESPAWN

}

@Suppress("RemoveRedundantQualifierName")
class PlayerSettings(
    val hub: Point,
    val death: Point,
    val arena: Point,
    val leaveSeconds: Int,
    val jobsPerPage: Int,
    jobs: Collection<JobId>,
    abilities: Map<AbilityId, AbilityDecision>,
    val disabledRespawn: DisabledRespawn = DisabledRespawn.IMMEDIATE_RESPAWN
) {

    private val abilities = java.util.Map.copyOf(abilities)
    val jobs: List<JobId> = java.util.List.copyOf(jobs)
    val spectator = arena.copy(y = arena.y + 8)
    val pages = (jobs.size - 1).coerceAtLeast(0) /
            jobsPerPage.coerceAtLeast(1) + 1

    fun ability(id: AbilityId): AbilityDecision =
        abilities[id] ?: AbilityDecision.DENY

}

sealed interface Destination {

    data object Hub : Destination
    data object AttachedHub : Destination
    data object Game : Destination
    data class Spectate(val point: Point? = null) : Destination

}

sealed interface Respawn {

    data object Hub : Respawn
    data class Countdown(val seconds: Int) : Respawn
    data class Spectate(val point: Point? = null) : Respawn

}

data class RespawnPlan(
    val point: Point,
    val destination: Destination?,
    val seconds: Int = 0,
    val nextTick: Boolean = false
)

data class Deadline(
    val operation: CommandId,
    val seconds: Int
)

data class Member(
    val connection: Connection,
    val operation: CommandId,
    val participation: Participation? = null,
    val state: PlayerState = PlayerState.HUB,
    val job: JobId? = null,
    val team: TeamId? = null,
    val page: Int = 0,
    val respawn: Deadline? = null,
    val leave: Deadline? = null,
    val entrance: CommandId? = null,
    val deferred: RespawnPlan? = null,
    val dead: Boolean = false,
    val position: Point? = null
)

interface RosterView<S : GameState> : ParticipantSnapshot {

    val mode: S
    val settings: PlayerSettings
    val members: Map<PlayerId, Member>

    fun teammate(member: Member): Point? {
        val team = member.team ?: return null
        return members.values.firstNotNullOfOrNull {
            if (
                it.team == team
                && it.connection != member.connection
                && !it.dead
                && it.state == PlayerState.IN_GAME
                && it.participation != null
            ) {
                it.position
            } else {
                null
            }
        }
    }

}

@Suppress("RemoveRedundantQualifierName")
class ModeStep<S : GameState> @JvmOverloads constructor(
    val state: S,
    actions: List<ModeAction> = emptyList(),
    effects: List<GameEffect> = emptyList()
) {

    val actions: List<ModeAction> = java.util.List.copyOf(actions)
    val effects: List<GameEffect> = java.util.List.copyOf(effects)

}

data class ModeAction(
    val target: Participation,
    val destination: Destination
)

interface PlayerRules<S : GameState> {

    fun initial(context: Creation): S

    fun phase(state: S): PhaseInstanceId

    fun advance(state: S, members: Map<PlayerId, Member>): ModeStep<S> =
        ModeStep(state)

    fun command(
        state: S,
        input: Envelope,
        members: Map<PlayerId, Member>
    ): ModeStep<S>? =
        null

    fun join(
        state: S,
        member: Member,
        source: JoinSource
    ): Destination

    fun leave(state: S, member: Member): S =
        state

    fun entered(
        state: S,
        member: Member,
        source: JoinSource
    ): S =
        state

    fun spawn(state: S, member: Member): Point?

    fun respawn(view: RosterView<S>, member: Member): Respawn

    fun ability(
        state: S,
        member: Member?,
        id: AbilityId
    ): AbilityDecision =
        AbilityDecision.PASS

    fun enabled(
        view: RosterView<S>,
        member: Member?,
        id: AbilityId
    ): Boolean =
        view.settings.ability(id).let {
            return if (it == AbilityDecision.DENY) {
                false
            } else {
                it.combine(ability(view.mode, member, id)) == AbilityDecision.ALLOW
            }
        }

    fun allowEntrance(
        state: S,
        member: Member
    ) =
        false

    fun teams(
        state: S,
        member: Member
    ): List<TeamId> =
        emptyList()

    fun showJobs(
        state: S,
        member: Member
    ) =
        member.state == PlayerState.HUB
                || member.state == PlayerState.RESPAWN

    fun allowJobs(
        state: S,
        member: Member
    ) =
        showJobs(state, member)

}

interface PlayerModes {

    fun <S : GameState> define(
        id: GameModeId,
        settings: PlayerSettings,
        rules: PlayerRules<S>
    ): GameModeDefinition<*>

}
