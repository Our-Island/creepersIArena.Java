package top.ourisland.creepersiarena.defaultcontent.game.mode.steal.runtime

import org.bukkit.Bukkit
import org.bukkit.entity.Player
import top.ourisland.creepersiarena.api.ability.AbilityContext
import top.ourisland.creepersiarena.api.ability.AbilityDecision
import top.ourisland.creepersiarena.api.ability.AbilityId
import top.ourisland.creepersiarena.api.ability.CoreAbilities
import top.ourisland.creepersiarena.api.game.GameSession
import top.ourisland.creepersiarena.api.game.flow.action.GameAction
import top.ourisland.creepersiarena.api.game.mode.GameRuntime
import top.ourisland.creepersiarena.api.game.mode.IModeAbilityPolicy
import top.ourisland.creepersiarena.api.game.mode.IModeTimeline
import top.ourisland.creepersiarena.api.game.mode.ModeLogic
import top.ourisland.creepersiarena.api.game.mode.context.TickContext
import top.ourisland.creepersiarena.defaultcontent.DefaultContentAbilities.*
import top.ourisland.creepersiarena.defaultcontent.DefaultContentAbilityChecks.enabled
import top.ourisland.creepersiarena.defaultcontent.DefaultModeIds
import top.ourisland.creepersiarena.defaultcontent.game.mode.steal.config.StealArenaConfig
import top.ourisland.creepersiarena.defaultcontent.game.mode.steal.config.StealModeConfig
import top.ourisland.creepersiarena.defaultcontent.game.mode.steal.model.StealTeam
import top.ourisland.creepersiarena.defaultcontent.game.mode.steal.runtime.mining.MiningRound
import java.util.*
import kotlin.random.Random

internal class StealMatch(
    val runtime: GameRuntime,
    val session: GameSession,
    val config: StealModeConfig,
    val arena: StealArenaConfig
) : ModeLogic.Events {

    val lobby = StealLobbyUi(this, StealReadyController(runtime, this))
    private val reducer = StealReducer(config, arena.redstoneTargetCount(), arena.tourPoints.size)
    private val presentation = StealPresentation(this, reducer.target)

    inner class View(
        val state: StealState,
        val mining: MiningRound
    ) {

        val match
            get() = this@StealMatch

    }

    @Volatile
    var view = View(StealState(), MiningRound(config.mineCooldownSeconds))
        private set

    val state
        get() = view.state
    val mining
        get() = view.mining

    fun team(id: UUID) =
        state.players.teams[id]

    fun isAlive(id: UUID) =
        id in state.players.alive

    fun participantIds() =
        state.players.teams.keys

    fun audience() =
        Bukkit.getOnlinePlayers()
                .filter {
                    val id = it.uniqueId
                    val data = runtime.sessionStore().get(it)
                    it.isOnline && (
                            id in session.players()
                                    || id in participantIds()
                                    || data?.state()?.isLobbyState == true
                            )
                }

    private fun waiting(players: List<Player>): Waiting {
        val ready = lobby.countReadyOnline()
        val requests = linkedMapOf<UUID, StealTeam?>()

        if (state.stage is Stage.Countdown && state.stage.remaining == 1) {
            players.forEach {
                val data = runtime.sessionStore().get(it) ?: return@forEach
                if (StealPlayerState.ready(data))
                    requests[it.uniqueId] = StealPlayerState.team(data)
            }
        }

        return Waiting(
            players.size,
            ready,
            requests,
            Random.nextLong()
        )
    }

    private fun features(waiting: Waiting?) =
        buildSet {
            val stage = state.stage
            fun gate(
                feature: Feature,
                id: AbilityId,
                phase: StealPhase = stage.phase,
                reason: String = id.path().value()
            ) =
                if (enabled(
                        runtime,
                        session,
                        id,
                        phase.name,
                        reason
                    )
                ) add(feature)
                else Unit

            gate(
                Feature.SYNC_BARRIERS, STEAL_SELECTION_BARRIERS,
                reason = "steal_selection_barriers_sync"
            )

            val locking = stage is Stage.Countdown
                    && stage.remaining == 1
                    && waiting != null
                    && waiting.ready >= config.requiredReadyPlayers(waiting.population)
            if (waiting != null)
                gate(Feature.WAITING_BAR, STEAL_WAITING_BOSSBAR)
            if (locking || stage is Stage.Tour)
                gate(Feature.TOUR, STEAL_SPECTATOR_TOUR, StealPhase.SPECTATOR_TOUR)

            val choosing = when (stage) {
                is Stage.Tour -> stage.remaining == 1 && state.players.teams.isNotEmpty()
                is Stage.Intermission -> stage.remaining == 1 && state.players.absent() == null
                else -> locking && Feature.TOUR !in this && waiting.requests.isNotEmpty()
            }

            if (choosing)
                gate(Feature.BARRIERS, STEAL_SELECTION_BARRIERS, StealPhase.CHOOSE_JOB)
            if (choosing || stage is Stage.Selection)
                gate(Feature.SELECTION, STEAL_CHOOSE_JOB_PHASE, StealPhase.CHOOSE_JOB)
            if (stage is Stage.Playing)
                gate(Feature.ROUND_BAR, STEAL_ROUND_BOSSBAR)
            if (stage is Stage.Intermission || stage is Stage.Final) {
                gate(Feature.CELEBRATION_BAR, STEAL_CELEBRATION_BOSSBAR)
                gate(Feature.FIREWORKS, STEAL_CELEBRATION_FIREWORKS)
            }
        }

    fun tick(): List<GameAction> {
        val audience = audience()
        val lobby = if (state.waiting) waiting(audience) else null
        val features = features(lobby)
        val stage = state.stage
        val round = mining
        val frame = if (stage is Stage.Playing) {
            val ending = stage.remaining <= 1 || state.players.elimination() != null
            round.advance(reducer.target, ending)
        } else null
        val command = StealCommand.Tick(
            features,
            lobby,
            frame?.score ?: 0,
            frame?.pending == true
        )
        val transition = reducer.reduce(state, command)
        val next = transition.state
        val nextMining = when {
            next.stage is Stage.Playing && stage !is Stage.Playing ->
                newRound(next.players)

            next.stage is Stage.Selection && stage !is Stage.Selection ->
                newRound()

            stage is Stage.Final && next.waiting ->
                newRound()

            else -> round
        }
        view = View(next, nextMining)
        return presentation.render(transition.effects, audience)
    }

    fun leave(id: UUID) {
        mining.leave(id)
        view = View(
            reducer.reduce(state, StealCommand.Leave(id)).state,
            mining
        )
    }

    fun death(player: Player) {
        val id = player.uniqueId
        if (!state.canPlay(id)) return
        mining.leave(id)
        view = View(reducer.reduce(state, StealCommand.Death(id)).state, mining)
        StealPlayerState.alive(runtime.sessionStore().get(player), false)
    }

    fun feedback(player: Player, decision: MiningRound.Decision) {
        if (decision == MiningRound.Ineligible) return
        val id = STEAL_OBJECTIVE_FEEDBACK
        if (enabled(
                runtime,
                session,
                id,
                state.phase.name,
                id.path().value()
            )
        ) presentation.feedback(player, decision)
    }

    private fun newRound(players: Participants = Participants()): MiningRound {
        mining.finish()
        return MiningRound(config.mineCooldownSeconds).apply {
            players.alive.forEach {
                join(it, players.teams[it] == StealTeam.BLUE)
            }
        }
    }

    fun stop() {
        val transition = reducer.reduce(state, StealCommand.Stop)
        view = View(transition.state, newRound())
        presentation.render(transition.effects, emptyList())
    }

}

internal class StealDefinition(private val match: StealMatch) : IModeTimeline, IModeAbilityPolicy {

    override fun type() =
        DefaultModeIds.STEAL

    override fun tick(ctx: TickContext) =
        match.tick()

    override fun onStop(ctx: TickContext) =
        match.stop()

    override fun contributeAbilityContext(builder: AbilityContext.Builder) {
        builder.phase(match.state.phase.name)
    }

    override fun evaluateAbility(id: AbilityId, context: AbilityContext?): AbilityDecision =
        when (id) {
            CoreAbilities.RESTING_REGENERATION ->
                if (context?.player()?.uniqueId?.let(match.state::canPlay) == true)
                    AbilityDecision.ALLOW
                else
                    AbilityDecision.DENY

            CoreAbilities.MUTATION ->
                AbilityDecision.DENY

            else ->
                AbilityDecision.PASS
        }

}
