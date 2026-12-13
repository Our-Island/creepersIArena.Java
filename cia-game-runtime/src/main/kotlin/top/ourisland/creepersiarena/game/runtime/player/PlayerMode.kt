package top.ourisland.creepersiarena.game.runtime.player

import top.ourisland.creepersiarena.api.ability.CoreAbilities
import top.ourisland.creepersiarena.game.api.*
import top.ourisland.creepersiarena.game.api.player.*

class RosterSnapshot<S : GameState> internal constructor(
    private val session: GameSessionId,
    private val revision: Long,
    private val phase: PhaseInstanceId,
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

    override fun phase() =
        phase

    override fun players(): Map<PlayerId, PlayerSnapshot> =
        attached

}

fun PlayerSettings.respawnPlan(
    decision: Respawn,
    enabled: Boolean,
    spawn: Point
): RespawnPlan = when (decision) {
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

fun <S : GameState> PlayerRules<S>.plan(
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
        immediate -> spawn(view.mode, member)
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
        settings: PlayerSettings,
        rules: PlayerRules<S>
    ) = PlayerMode(
        id,
        settings,
        connections,
        rules
    )

}

class PlayerMode<S : GameState>(
    private val id: GameModeId,
    private val settings: PlayerSettings,
    private val connections: PlayerLifecycleManager,
    private val rules: PlayerRules<S>
) : GameModeDefinition<RosterSnapshot<S>> {

    override fun id() =
        id

    override fun createSession(context: Creation) =
        object : GameSessionLogic<RosterSnapshot<S>> {

            override fun initialState(): RosterSnapshot<S> {
                val state = rules.initial(context)
                return RosterSnapshot(
                    context.session,
                    0,
                    rules.phase(state),
                    state,
                    settings,
                    emptyMap(),
                    CombatHistory()
                )
            }

            override fun reduce(state: RosterSnapshot<S>, input: Envelope) =
                PlayerReducer(
                    state,
                    rules,
                    connections,
                    input
                ).reduce()

            override fun snapshot(state: RosterSnapshot<S>, revision: Long) =
                state.also {
                    check(it.revision() == revision)
                }

        }

}
