@file:Suppress("RemoveRedundantQualifierName")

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

class AbilityRule @JvmOverloads constructor(
    private val decision: AbilityDecision,
    phases: Collection<String>? = null,
) {

    private val phases = phases?.let { java.util.Set.copyOf(it) }

    fun at(phase: String?): AbilityDecision =
        when {
            phases == null || phase != null && phase in phases -> decision
            else -> AbilityDecision.DENY
        }

}

@Suppress("RemoveRedundantQualifierName")
class PlayerSettings(
    val hub: Point,
    val death: Point,
    val arena: Point,
    val leaveSeconds: Int,
    val jobsPerPage: Int,
    jobs: Collection<JobId>,
    abilities: Map<AbilityId, AbilityRule>,
    val disabledRespawn: DisabledRespawn = DisabledRespawn.IMMEDIATE_RESPAWN
) {

    private val abilities = java.util.Map.copyOf(abilities)
    val jobs: List<JobId> = java.util.List.copyOf(jobs)
    val spectator = arena.copy(y = arena.y + 8)
    val pages = (jobs.size - 1).coerceAtLeast(0) /
            jobsPerPage.coerceAtLeast(1) + 1

    fun withAbilities(
        rules: Map<AbilityId, AbilityRule>,
        fallback: DisabledRespawn,
    ) =
        PlayerSettings(
            hub,
            death,
            arena,
            leaveSeconds,
            jobsPerPage,
            jobs,
            rules,
            fallback
        )

    fun ability(id: AbilityId, phase: String?): AbilityDecision =
        abilities[id]?.at(phase) ?: AbilityDecision.DENY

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

@JvmRecord
data class LobbySelection(
    val job: JobId?,
    val team: TeamId?,
    val page: Int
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

fun interface ReadyRequests {

    fun toggle(view: RosterView<*>, member: Member)

}

fun interface ActiveRoster {

    fun current(): RosterView<*>?

}

interface RosterView<S : GameState> : ParticipantSnapshot {

    val mode: S
    val settings: PlayerSettings
    val members: Map<PlayerId, Member>

    fun member(id: UUID): Member? =
        members[PlayerId(id)]

    fun enabled(member: Member?, ability: AbilityId): Boolean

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
    effects: List<GameEffect> = emptyList(),
    val rotateArena: Boolean = false,
) {

    val actions: List<ModeAction> = java.util.List.copyOf(actions)
    val effects: List<GameEffect> = java.util.List.copyOf(effects)

}

data class ModeAction(
    val target: Member,
    val destination: Destination
)

interface TickObservation

interface PlayerRules<S : GameState> {

    fun initial(context: Creation): S

    fun phase(state: S): PhaseInstanceId

    fun advance(
        view: RosterView<S>,
        observation: TickObservation?
    ): ModeStep<S>? =
        ModeStep(view.mode)

    fun death(
        view: RosterView<S>,
        victim: Member,
        killer: Member?
    ): ModeStep<S> =
        ModeStep(view.mode)

    fun assignTeam(
        view: RosterView<S>,
        member: Member
    ): TeamId? =
        member.team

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

    fun teamAfterLeave(member: Member): TeamId? = member.team

    fun leave(state: S, member: Member): S =
        state

    fun entered(
        state: S,
        member: Member,
        source: JoinSource
    ): S =
        state

    fun spawn(
        view: RosterView<S>,
        member: Member
    ): Point?

    fun respawn(
        view: RosterView<S>,
        member: Member
    ): Respawn

    fun ability(
        state: S,
        member: Member?,
        id: AbilityId
    ): AbilityDecision =
        AbilityDecision.PASS

    fun phaseName(state: S): String? = null

    fun enabled(
        view: RosterView<S>,
        member: Member?,
        id: AbilityId,
        phase: String? = phaseName(view.mode),
    ): Boolean {
        val configured = view.settings.ability(id, phase)
        if (configured == AbilityDecision.DENY) return false
        return configured.combine(ability(view.mode, member, id)) == AbilityDecision.ALLOW
    }

    fun canToggleReady(
        state: S,
        member: Member
    ) =
        false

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

    fun allowSkillTicks(state: S, member: Member) = true

    fun acceptsLobbyInput(state: S, member: Member) =
        member.state.isLobbyState
                || showJobs(state, member)
                || teams(state, member).isNotEmpty()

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

@JvmRecord
data class PlayerModeConfig<S : GameState>(
    val settings: PlayerSettings,
    val rules: PlayerRules<S>
)

interface PlayerModes {

    /** Called once per session after arena selection. Rules must be immutable and thread-safe. */
    fun <S : GameState> define(
        id: GameModeId,
        factory: java.util.function.Function<Creation, PlayerModeConfig<S>>
    ): GameModeDefinition<*>

}
