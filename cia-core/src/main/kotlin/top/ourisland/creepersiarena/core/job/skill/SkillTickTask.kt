package top.ourisland.creepersiarena.core.job.skill

import org.bukkit.Bukkit
import org.bukkit.entity.Player
import org.bukkit.plugin.Plugin
import top.ourisland.creepersiarena.api.ability.CoreAbilities
import top.ourisland.creepersiarena.api.ability.IAbilityGate
import top.ourisland.creepersiarena.api.game.mode.context.ModePlayerContext
import top.ourisland.creepersiarena.api.game.player.PlayerSessionStore
import top.ourisland.creepersiarena.api.game.player.PlayerState
import top.ourisland.creepersiarena.api.skill.event.SkillContext
import top.ourisland.creepersiarena.api.skill.event.impl.TickEvent
import top.ourisland.creepersiarena.core.game.ModeView
import top.ourisland.creepersiarena.core.job.skill.runtime.SkillRegistry
import top.ourisland.creepersiarena.core.job.skill.runtime.SkillRuntime
import top.ourisland.creepersiarena.core.job.skill.ui.SkillHotbarRenderer
import top.ourisland.creepersiarena.game.runtime.ScaledTickAccumulator
import java.util.concurrent.atomic.AtomicLong
import java.util.function.DoubleSupplier
import java.util.function.IntSupplier
import java.util.function.Supplier

class SkillTickTask(
    private val sessions: PlayerSessionStore,
    private val modeView: Supplier<ModeView?>?,
    private val registry: SkillRegistry,
    private val runtime: SkillRuntime,
    private val plugin: Plugin,
    private val renderer: SkillHotbarRenderer,
    private val tickScale: DoubleSupplier?,
    private val maxSteps: IntSupplier?,
    private val abilities: Supplier<IAbilityGate?>?,
) {

    private val clock = ScaledTickAccumulator()
    private val tick = AtomicLong()

    fun nowTick() =
        tick.get()

    fun tick() {
        val steps = clock.steps(tickScale?.asDouble ?: 1.0, maxSteps?.asInt ?: 1)
        if (steps <= 0) return
        val players = Bukkit.getOnlinePlayers().filter(::eligible)
        var now = nowTick()
        repeat(steps) {
            now = tick.incrementAndGet()
            for (player in players) {
                val event = TickEvent(now)
                val context = SkillContext(
                    player,
                    plugin,
                    event,
                    null,
                    null,
                    now,
                    runtime.skillConfig(),
                )
                runtime.handle(context)
            }
        }

        players.forEach {
            val gate = abilities?.get() ?: return@forEach
            if (gate.isEnabled(
                    CoreAbilities.SKILL_HOTBAR,
                    it,
                    "skill_hotbar"
                )
            ) {
                renderer.render(
                    it,
                    registry.skillsOf(it),
                    now
                )
            }
        }
    }

    private fun eligible(player: Player): Boolean {
        val session = sessions.get(player) ?: return false
        if (session.state() != PlayerState.IN_GAME) return false
        val gate = abilities?.get() ?: return false
        if (!gate.isEnabled(CoreAbilities.SKILL_RUNTIME, player, "skill_runtime")) return false
        val manager = modeView?.get() ?: return true
        val game = manager.active() ?: return true
        val flow = manager.playerFlow() ?: return true
        val mode = manager.runtime() ?: return true
        if (player.uniqueId !in game.players()) return false
        val context = ModePlayerContext(mode, game, player, session, player.location)
        return try {
            flow.allowGameplaySkillRuntime(context)
        } catch (_: Throwable) {
            false
        }
    }

}
