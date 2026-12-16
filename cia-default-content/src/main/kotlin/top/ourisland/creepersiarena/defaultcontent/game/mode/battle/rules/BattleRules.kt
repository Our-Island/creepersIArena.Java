package top.ourisland.creepersiarena.defaultcontent.game.mode.battle.rules

import top.ourisland.creepersiarena.api.game.mode.context.JoinSource
import top.ourisland.creepersiarena.defaultcontent.DefaultContentAbilities.BATTLE_BOSSBAR
import top.ourisland.creepersiarena.defaultcontent.DefaultContentAbilities.BATTLE_MAP_PROGRESS_ROTATION
import top.ourisland.creepersiarena.defaultcontent.DefaultContentAbilities.BATTLE_PROGRESS_FEEDBACK
import top.ourisland.creepersiarena.defaultcontent.game.mode.battle.config.BattleModeConfig
import top.ourisland.creepersiarena.game.api.*
import top.ourisland.creepersiarena.game.api.player.*
import kotlin.random.Random

internal data class BattleProgress(
    override val recipient: Participation,
    val progress: Int,
    val target: Int,
) : RecipientEffect

internal class BattleDisplay(
    val arena: ArenaId,
    val score: BattleScore,
    val target: Int,
    val teams: Int,
    val action: BattleEffect.Display,
    audience: Collection<Connection>,
) : GameEffect {

    val audience: Set<Connection> = java.util.Set.copyOf(audience)

}

internal class BattleRules(
    private val config: BattleModeConfig,
    spawns: Map<String, List<Point>>,
) : PlayerRules<BattleState> {

    private val groups = spawns.mapValues { (_, points) -> points.toList() }
    private val reducer = BattleReducer(config)
    private val teams = BattlePlayerPolicy(config).teams

    private fun policy(member: Member) =
        BattlePlayerPolicy(
            config,
            Random(member.operation.value.leastSignificantBits)
        )

    override fun initial(context: Creation) =
        BattleState(
            context.arena,
            phase = PhaseInstanceId(context.session.value)
        )

    override fun phase(state: BattleState) =
        state.phase

    override fun join(
        state: BattleState,
        member: Member,
        source: JoinSource
    ) =
        when (source) {
            JoinSource.SERVER_JOIN -> Destination.Hub
            JoinSource.HUB_REQUEST,
            JoinSource.HUB_ENTRANCE -> Destination.Game
        }

    override fun allowEntrance(state: BattleState, member: Member) =
        config.entranceEnabled

    override fun teams(state: BattleState, member: Member) =
        teams

    override fun assignTeam(view: RosterView<BattleState>, member: Member) =
        policy(member).assign(
            member.team,
            member.participation != null,
            view.members.values.asSequence()
                    .filter { it.participation != null && it.connection != member.connection }
                    .map { it.team },
        )

    override fun spawn(view: RosterView<BattleState>, member: Member): Point {
        val team = member.team?.let { it.number ?: 0 }
        val points = groups["team-$team"].orEmpty().ifEmpty { groups["default"].orEmpty() }
        if (points.isEmpty()) return view.settings.arena
        val positions = view.members.values.mapNotNull { it.position }
        return points[policy(member).spawn(points, positions)]
    }

    override fun respawn(view: RosterView<BattleState>, member: Member) =
        when (member.participation) {
            null -> Respawn.Hub
            else -> Respawn.Countdown(config.respawnTimeSeconds)
        }

    override fun death(
        view: RosterView<BattleState>,
        victim: Member,
        killer: Member?,
    ): ModeStep<BattleState> {
        fun Member.fighter() =
            Fighter(connection.player.value, team)

        fun Member.playing() =
            participation != null && state == PlayerState.IN_GAME

        if (killer == null
            || !killer.playing()
            || !victim.playing()
        ) return ModeStep(view.mode)

        val kill = BattleCommand.Kill(
            killer.fighter(),
            victim.fighter(),
            view.members.values.count { it.playing() },
        )
        val result = reducer.reduce(view.mode, kill)
        if (!result.accepted
            || !enabled(
                view,
                killer,
                BATTLE_PROGRESS_FEEDBACK,
                "BATTLE"
            )
        ) return ModeStep(result.state)

        val feedback = BattleProgress(
            checkNotNull(killer.participation),
            result.state.score.progress,
            config.mapProgressTarget,
        )
        return ModeStep(result.state, effects = listOf(feedback))
    }

    override fun advance(
        view: RosterView<BattleState>,
        observation: TickObservation?,
    ): ModeStep<BattleState> {
        val tick = BattleCommand.Tick(
            bar = enabled(view, null, BATTLE_BOSSBAR),
            rotate = enabled(view, null, BATTLE_MAP_PROGRESS_ROTATION),
        )
        val result = reducer.reduce(view.mode, tick)
        val attached = view.members.values.filter { it.participation != null }
        val actions = when (BattleEffect.ReturnToHub) {
            in result.effects -> attached.map { ModeAction(it, Destination.Hub) }
            else -> emptyList()
        }
        val displays = result.effects
                .filterIsInstance<BattleEffect.Display>()
                .map { action ->
                    val audience = when (action) {
                        BattleEffect.ShowBar -> attached.filter { it.state == PlayerState.IN_GAME }
                        BattleEffect.HideBar -> emptyList()
                        BattleEffect.Announce,
                        BattleEffect.Result -> attached
                    }

                    BattleDisplay(
                        result.state.arena,
                        result.state.score,
                        config.mapProgressTarget,
                        config.maxTeam,
                        action,
                        audience.map { it.connection },
                    )
                }

        return ModeStep(
            result.state,
            actions,
            displays,
            rotateArena = BattleEffect.Rotate in result.effects,
        )
    }

}
