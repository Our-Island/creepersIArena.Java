package top.ourisland.creepersiarena.game.runtime.player

import top.ourisland.creepersiarena.api.ability.AbilityId
import top.ourisland.creepersiarena.api.ability.CoreAbilities
import top.ourisland.creepersiarena.game.api.*
import top.ourisland.creepersiarena.game.api.player.*
import java.util.function.Function

class RosterSnapshot<S : GameState> internal constructor(
    private val session: GameSessionId,
    private val revision: Long,
    private val rules: PlayerRules<S>,
    override val mode: S,
    override val settings: PlayerSettings,
    members: Map<PlayerId, Member>,
    val combat: CombatHistory
) : GameState, RosterView<S> {

    override val members: Map<PlayerId, Member> =
        java.util.Collections.unmodifiableMap(LinkedHashMap(members))
    private val attached = java.util.Map.copyOf(
        members.mapNotNull { (id, member) ->
            member.participation?.let {
                id to PlayerSnapshot(it, member.state)
            }
        }.toMap()
    )

    override fun session() =
        session

    override fun revision() =
        revision

    private val phase = rules.phase(mode)

    override fun phase() =
        phase

    fun teams(member: Member) =
        rules.teams(mode, member)

    val phaseName
        get() = rules.phaseName(mode)

    fun ability(member: Member?, id: AbilityId) =
        rules.ability(mode, member, id)

    override fun enabled(member: Member?, ability: AbilityId) =
        rules.enabled(this, member, ability)

    fun allowSkillTicks(member: Member) =
        rules.allowSkillTicks(mode, member)

    fun acceptsLobbyInput(member: Member) =
        rules.acceptsLobbyInput(mode, member)

    fun allowEntrance(member: Member) =
        rules.allowEntrance(mode, member)

    fun showJobs(member: Member) =
        rules.showJobs(mode, member)

    internal fun selectionAfterLeave(member: Member) =
        LobbySelection(member.job, rules.teamAfterLeave(member), member.page)

    fun respawnPlan(member: Member) =
        if (member.dead && member.state == PlayerState.HUB) {
            RespawnPlan(settings.hub, Destination.Hub)
        } else {
            rules.plan(this, member)
        }

    override fun players(): Map<PlayerId, PlayerSnapshot> =
        attached

}

fun PlayerSettings.respawnPlan(
    decision: Respawn,
    enabled: Boolean,
    spawn: Point
): RespawnPlan =
    when (decision) {
        Respawn.Hub ->
            RespawnPlan(hub, Destination.Hub)

        is Respawn.Spectate -> {
            val point = decision.point ?: death
            RespawnPlan(point, Destination.Spectate(point))
        }

        is Respawn.Countdown -> when {
            !enabled && disabledRespawn == DisabledRespawn.HUB ->
                RespawnPlan(
                    hub,
                    Destination.Hub
                )

            !enabled && disabledRespawn == DisabledRespawn.SPECTATE ->
                RespawnPlan(
                    spectator,
                    Destination.Spectate(spectator),
                    nextTick = true
                )

            !enabled || decision.seconds <= 0 ->
                RespawnPlan(
                    spawn,
                    Destination.Game,
                    nextTick = true
                )

            else -> RespawnPlan(
                death,
                null,
                decision.seconds
            )
        }
    }

private fun <S : GameState> PlayerRules<S>.plan(
    view: RosterSnapshot<S>,
    member: Member
): RespawnPlan {
    val decision = respawn(view, member)
    val enabled = decision !is Respawn.Countdown ||
            enabled(view, member, CoreAbilities.RESPAWN_COUNTDOWN)
    val immediate = decision is Respawn.Countdown &&
            (when {
                enabled -> decision.seconds <= 0
                else -> view.settings.disabledRespawn == DisabledRespawn.IMMEDIATE_RESPAWN
            })
    val spawn = when {
        immediate -> spawn(view, member)
        else -> null
    }
    return view.settings.respawnPlan(
        decision,
        enabled,
        spawn ?: view.settings.hub
    )
}

class SessionPlayerModes(private val connections: PlayerLifecycleManager) : PlayerModes {

    override fun <S : GameState> define(
        id: GameModeId,
        factory: Function<Creation, PlayerModeConfig<S>>
    ): GameModeDefinition<RosterSnapshot<S>> =
        Definition(id, connections, factory)

    class Definition<S : GameState> internal constructor(
        private val id: GameModeId,
        private val connections: PlayerLifecycleManager,
        private val factory: Function<Creation, PlayerModeConfig<S>>,
    ) : GameModeDefinition<RosterSnapshot<S>> {

        override fun id() =
            id

        override fun createSession(context: Creation): GameSessionLogic<RosterSnapshot<S>> {
            val (settings, rules) = factory.apply(context)
            return PlayerSessionLogic(context, connections, settings, rules)
        }

    }

}

private class PlayerSessionLogic<S : GameState>(
    private val context: Creation,
    private val connections: PlayerLifecycleManager,
    private val settings: PlayerSettings,
    private val rules: PlayerRules<S>
) : GameSessionLogic<RosterSnapshot<S>> {

    override fun initialState() = RosterSnapshot(
        context.session,
        0,
        rules,
        rules.initial(context),
        settings,
        emptyMap(),
        CombatHistory()
    )

    override fun reduce(state: RosterSnapshot<S>, input: Envelope) =
        PlayerReducer(state, rules, connections, input).reduce()

    override fun snapshot(state: RosterSnapshot<S>, revision: Long) =
        state.also { check(it.revision() == revision) }

}
