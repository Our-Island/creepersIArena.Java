package top.ourisland.creepersiarena.defaultcontent.game.mode.battle

import org.bukkit.Bukkit
import org.bukkit.entity.Player
import top.ourisland.creepersiarena.api.game.GameSession
import top.ourisland.creepersiarena.api.game.mode.GameRuntime
import top.ourisland.creepersiarena.api.game.mode.ModeLogic
import top.ourisland.creepersiarena.api.game.player.PlayerState
import top.ourisland.creepersiarena.defaultcontent.DefaultContentAbilities.BATTLE_BOSSBAR
import top.ourisland.creepersiarena.defaultcontent.DefaultContentAbilities.BATTLE_MAP_PROGRESS_ROTATION
import top.ourisland.creepersiarena.defaultcontent.DefaultContentAbilityChecks.enabled
import top.ourisland.creepersiarena.defaultcontent.game.mode.battle.config.BattleModeConfig
import java.util.*
import java.util.concurrent.ConcurrentHashMap

internal class BattleMatch(
    val runtime: GameRuntime,
    val session: GameSession,
    val config: BattleModeConfig
) : ModeLogic.Events {

    val respawns = ConcurrentHashMap<UUID, BattleRespawn>()
    private val reducer = BattleReducer(config)
    private val presentation = BattlePresentation(this)
    private var state = BattleState()

    fun fighter(player: Player?): Fighter? {
        if (player == null || !player.isOnline || player.uniqueId !in session.players()) return null
        val data = runtime.sessionStore().get(player) ?: return null
        if (data.state() != PlayerState.IN_GAME) return null
        return Fighter(player.uniqueId, data.selectedTeam())
    }

    fun kill(killer: Player?, victim: Player) {
        val attacker = fighter(killer) ?: return
        val target = fighter(victim) ?: return
        if (attacker.id == target.id || BattlePlayerPolicy.cancelDamage(attacker, target)) return
        val population = session.players().count { fighter(Bukkit.getPlayer(it)) != null }
        apply(BattleCommand.Kill(attacker, target, population))
    }

    fun tick() =
        when {
            state.rotating -> emptyList()
            else -> {
                val bar = enabled(runtime, session, BATTLE_BOSSBAR, null, "battle_bossbar")
                val rotate = state.score.progress >= config.mapProgressTarget && enabled(
                    runtime,
                    session,
                    BATTLE_MAP_PROGRESS_ROTATION,
                    null,
                    "battle_map_progress_rotation"
                )
                apply(BattleCommand.Tick(bar, rotate))
            }
        }

    fun leave(player: Player) {
        val pending = respawns.remove(player.uniqueId) ?: return
        when {
            runtime.sessionStore().get(player) === pending.session -> pending.finish(player, true)
            else -> pending.task?.close()
        }
    }

    fun stop() {
        for (id in respawns.keys) {
            val player = Bukkit.getPlayer(id)
            if (player != null) leave(player)
            else respawns.remove(id)?.task?.close()
        }
        apply(BattleCommand.Stop)
    }

    private fun apply(command: BattleCommand) =
        reducer.reduce(state, command).let { transition ->
            state = transition.state
            transition.effects.mapNotNull { presentation.render(it, state.score) }
        }

}
