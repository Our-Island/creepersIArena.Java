package top.ourisland.creepersiarena.defaultcontent.game.mode.steal.scenario

import org.bukkit.Location
import org.bukkit.entity.Player
import top.ourisland.creepersiarena.api.ability.AbilityDecision.ALLOW
import top.ourisland.creepersiarena.api.ability.AbilityId
import top.ourisland.creepersiarena.api.ability.CoreAbilities.RESPAWN_COUNTDOWN
import top.ourisland.creepersiarena.defaultcontent.DefaultContentAbilities.BATTLE_BOSSBAR
import top.ourisland.creepersiarena.defaultcontent.DefaultContentAbilities.BATTLE_MAP_PROGRESS_ROTATION
import top.ourisland.creepersiarena.defaultcontent.DefaultContentAbilities.BATTLE_PROGRESS_FEEDBACK
import top.ourisland.creepersiarena.defaultcontent.DefaultContentAbilities.BATTLE_RESPAWN_RECOVERY
import top.ourisland.creepersiarena.defaultcontent.DefaultContentAbilities.BATTLE_RESPAWN_VISUALS
import top.ourisland.creepersiarena.defaultcontent.DefaultContentAbilities.STEAL_CELEBRATION_BOSSBAR
import top.ourisland.creepersiarena.defaultcontent.DefaultContentAbilities.STEAL_CELEBRATION_FIREWORKS
import top.ourisland.creepersiarena.defaultcontent.DefaultContentAbilities.STEAL_CHOOSE_JOB_PHASE
import top.ourisland.creepersiarena.defaultcontent.DefaultContentAbilities.STEAL_OBJECTIVE_FEEDBACK
import top.ourisland.creepersiarena.defaultcontent.DefaultContentAbilities.STEAL_ROUND_BOSSBAR
import top.ourisland.creepersiarena.defaultcontent.DefaultContentAbilities.STEAL_SELECTION_BARRIERS
import top.ourisland.creepersiarena.defaultcontent.DefaultContentAbilities.STEAL_SPECTATOR_TOUR
import top.ourisland.creepersiarena.defaultcontent.DefaultContentAbilities.STEAL_WAITING_BOSSBAR
import top.ourisland.creepersiarena.defaultcontent.game.mode.steal.rules.StealPhase
import top.ourisland.creepersiarena.game.api.*
import top.ourisland.creepersiarena.game.api.player.*
import top.ourisland.creepersiarena.game.runtime.player.*
import java.util.*

internal class ModeScenarioSession<S : GameState>(
    mode: GameModeId,
    rules: PlayerRules<S>,
    anchor: Location,
    players: List<Player>,
) {

    private val point = with(anchor) { Point(world.uid, x, y, z, yaw, pitch) }
    private val context = Creation(GameSessionId(UUID.randomUUID()), mode, ArenaId("probe"))
    private val connections = PlayerLifecycleManager()
    private val logic = SessionPlayerModes(connections)
            .define(mode) {
                PlayerModeConfig(settings(emptySet()), rules)
            }
            .createSession(context)

    var roster = logic.initialState()
        private set

    init {
        players.forEach {
            val connection = connections.connect(PlayerId(it.uniqueId))
            submit(
                Login(
                    connection,
                    LobbySelection(null, null, 0)
                )
            )
        }
    }

    fun member(player: Player) =
        checkNotNull(roster.member(player.uniqueId))

    fun configure(disabled: Set<AbilityId>) =
        submit(ReloadPlayers(settings(disabled)))

    fun act(player: Player, action: PlayerAction) =
        submit(PlayerInput(member(player), action))

    fun step(observation: TickObservation? = null) =
        submit(LogicalStep(observation))

    private fun submit(command: GameCommand): List<GameEffect> {
        val player = (command as? PlayerInput)?.connection?.player
        val envelope = Envelope(
            CommandId(UUID.randomUUID()),
            context.session,
            roster.revision(),
            roster.phase(),
            player?.let { roster.members.getValue(it).participation },
            command,
        )
        val result = logic.reduce(roster, envelope)
        check(result.accepted) { "Rejected $command in ${roster.phaseName}" }
        roster = result.state
        return result.effects
    }

    private fun settings(disabled: Set<AbilityId>): PlayerSettings {
        val abilities = setOf(
            RESPAWN_COUNTDOWN,
            BATTLE_RESPAWN_RECOVERY,
            BATTLE_RESPAWN_VISUALS,
            BATTLE_BOSSBAR,
            BATTLE_MAP_PROGRESS_ROTATION,
            BATTLE_PROGRESS_FEEDBACK,
            STEAL_WAITING_BOSSBAR,
            STEAL_SPECTATOR_TOUR,
            STEAL_CHOOSE_JOB_PHASE,
            STEAL_ROUND_BOSSBAR,
            STEAL_CELEBRATION_BOSSBAR,
            STEAL_SELECTION_BARRIERS,
            STEAL_OBJECTIVE_FEEDBACK,
            STEAL_CELEBRATION_FIREWORKS,
        )
        return PlayerSettings(
            point, point, point, 0, 1, emptyList(),
            (abilities - disabled).associateWith { ability ->
                val phase = when (ability) {
                    BATTLE_PROGRESS_FEEDBACK -> "BATTLE"
                    STEAL_SPECTATOR_TOUR -> StealPhase.SPECTATOR_TOUR.name
                    STEAL_CHOOSE_JOB_PHASE -> StealPhase.CHOOSE_JOB.name
                    STEAL_ROUND_BOSSBAR, STEAL_OBJECTIVE_FEEDBACK -> StealPhase.ROUND_PLAYING.name
                    else -> null
                }
                AbilityRule(ALLOW, phase?.let { listOf(it) })
            },
        )
    }

}
