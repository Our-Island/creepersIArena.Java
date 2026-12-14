@file:Suppress("RemoveRedundantQualifierName")

package top.ourisland.creepersiarena.defaultcontent.game.mode.steal.runtime

import top.ourisland.creepersiarena.api.ability.AbilityDecision
import top.ourisland.creepersiarena.api.ability.AbilityId
import top.ourisland.creepersiarena.api.ability.CoreAbilities
import top.ourisland.creepersiarena.api.game.mode.context.JoinSource
import top.ourisland.creepersiarena.defaultcontent.game.mode.steal.config.StealModeConfig
import top.ourisland.creepersiarena.defaultcontent.game.mode.steal.model.StealTeam
import top.ourisland.creepersiarena.defaultcontent.game.mode.steal.runtime.StealEffect.*
import top.ourisland.creepersiarena.defaultcontent.game.mode.steal.runtime.mining.MiningRound
import top.ourisland.creepersiarena.game.api.*
import top.ourisland.creepersiarena.game.api.player.*
import java.util.*

internal data class StealSessionState(
    val phase: PhaseInstanceId,
    val config: StealModeConfig,
    val match: StealState = StealState(),
) : GameState

internal class StealFrame(
    val match: StealState,
    effects: List<StealEffect>,
    audience: Collection<Member>,
) : GameEffect {

    val effects: List<StealEffect> = java.util.List.copyOf(effects)
    val audience: List<Member> = java.util.List.copyOf(audience)

}

internal class StealPlayerRules(
    private val config: StealModeConfig,
    private val spectator: Point,
    spawns: Map<String, List<Point>>,
    physicalTargets: Int,
    tourPoints: Int,
) : PlayerRules<StealSessionState> {

    private val groups = spawns
            .mapValues { (_, points) -> points.toList() }
    private val reducer = StealReducer(config, physicalTargets, tourPoints)
    private val teams = listOf(StealTeam.RED.id(), StealTeam.BLUE.id())

    val target get() = reducer.target

    override fun initial(context: Creation) =
        StealSessionState(PhaseInstanceId(context.session.value), config)

    override fun phase(state: StealSessionState) =
        state.phase

    override fun phaseName(state: StealSessionState) =
        state.match.phase.name

    override fun join(state: StealSessionState, member: Member, source: JoinSource) =
        when {
            !state.match.waiting -> Destination.Spectate(spectator)
            source == JoinSource.HUB_REQUEST -> Destination.AttachedHub
            else -> Destination.Hub
        }

    override fun canToggleReady(state: StealSessionState, member: Member) =
        state.match.waiting

    override fun teams(state: StealSessionState, member: Member) =
        if (state.match.waiting) teams else emptyList()

    override fun allowSkillTicks(state: StealSessionState, member: Member) =
        state.match.canPlay(member.connection.player.value)

    override fun acceptsLobbyInput(state: StealSessionState, member: Member) =
        when (member.state) {
            PlayerState.HUB -> state.match.waiting
            PlayerState.IN_GAME -> showJobs(state, member)
            else -> false
        }

    override fun showJobs(state: StealSessionState, member: Member) =
        when {
            state.match.waiting -> false
            state.match.stage is Stage.Selection ->
                member.state == PlayerState.IN_GAME
                        && member.connection.player.value in state.match.players.teams

            else ->
                config.allowRespawnJobSelection && member.state == PlayerState.RESPAWN
        }

    override fun ability(state: StealSessionState, member: Member?, id: AbilityId) =
        when (id) {
            CoreAbilities.RESTING_REGENERATION ->
                if (member != null && state.match.canPlay(member.connection.player.value))
                    AbilityDecision.ALLOW
                else
                    AbilityDecision.DENY

            CoreAbilities.MUTATION -> AbilityDecision.DENY
            else -> AbilityDecision.PASS
        }

    override fun assignTeam(view: RosterView<StealSessionState>, member: Member) =
        view.mode.match.players.teams[member.connection.player.value]?.id()

    override fun spawn(view: RosterView<StealSessionState>, member: Member): Point {
        val points = groups[member.team?.value()].orEmpty()
        if (points.isEmpty()) return groups["default"]?.firstOrNull() ?: view.settings.arena
        return points[Math.floorMod(member.connection.player.value.hashCode(), points.size)]
    }

    override fun respawn(view: RosterView<StealSessionState>, member: Member): Respawn {
        val players = view.mode.match.players
        val victim = member.connection.player.value
        val team = players.teams[victim] ?: return Respawn.Spectate(spectator)
        val teammate = players.teams.keys.firstOrNull {
            it != victim && it in players.alive && players.teams[it] == team
        }
        val point = teammate?.let { view.members[PlayerId(it)]?.position }
        return Respawn.Spectate(point ?: spectator)
    }

    override fun teamAfterLeave(member: Member) = null

    override fun leave(state: StealSessionState, member: Member): StealSessionState {
        val leave = StealCommand.Leave(member.connection.player.value)
        return state.copy(match = reducer.reduce(state.match, leave).state)
    }

    override fun death(
        view: RosterView<StealSessionState>,
        victim: Member,
        killer: Member?,
    ): ModeStep<StealSessionState> {
        val death = StealCommand.Death(victim.connection.player.value)
        val result = reducer.reduce(view.mode.match, death)
        return ModeStep(view.mode.copy(match = result.state))
    }

    override fun advance(
        view: RosterView<StealSessionState>,
        observation: TickObservation?,
    ): ModeStep<StealSessionState>? {
        val match = view.mode.match
        val frame = observation as? MiningRound.Frame
        if (match.stage is Stage.Playing && frame == null) return null
        if (match.stage !is Stage.Playing && observation != null) return null

        val waiting = if (match.waiting) waiting(view) else null
        val features = match.features(config, waiting) { id, phase, _ ->
            enabled(
                view,
                null,
                id,
                phase.name
            )
        }
        val tick = StealCommand.Tick(
            features,
            waiting,
            frame?.score ?: 0,
            frame?.pending == true
        )
        val transition = reducer.reduce(match, tick)
        val next = transition.state
        val effects = transition.effects
        val phase = if (next.phase == match.phase) view.phase() else {
            val session = view.session().value
            val generation = session.leastSignificantBits xor (view.revision() + 1)
            PhaseInstanceId(UUID(session.mostSignificantBits, generation))
        }
        val actions = when {
            Spectate in effects ->
                view.members.values.map {
                    ModeAction(it, Destination.Spectate(spectator))
                }

            SelectJobs in effects || StartRound in effects ->
                next.players.teams.keys.mapNotNull { id ->
                    view.members[PlayerId(id)]?.let { ModeAction(it, Destination.Game) }
                }

            ReturnToHub in effects ->
                view.members.values.map { ModeAction(it, Destination.Hub) }

            else -> emptyList()
        }
        val presentation = effects - ReturnToHub
        val frames =
            if (presentation.isEmpty())
                emptyList()
            else
                listOf(
                    StealFrame(
                        next,
                        presentation,
                        view.members.values
                    )
                )
        return ModeStep(
            view.mode.copy(phase = phase, match = next),
            actions,
            frames
        )
    }

    private fun waiting(view: RosterView<StealSessionState>): Waiting {
        val ready = view.members.values.filter {
            it.state == PlayerState.HUB && it.participation != null
        }
        val requests = ready.associate {
            it.connection.player.value to StealTeam.fromId(it.team)
        }
        val seed = view.session().value.leastSignificantBits xor view.revision()
        return Waiting(
            view.members.size,
            ready.size,
            requests,
            seed
        )
    }

}
