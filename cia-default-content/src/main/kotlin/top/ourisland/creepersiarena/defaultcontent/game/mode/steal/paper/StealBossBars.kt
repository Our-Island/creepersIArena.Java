package top.ourisland.creepersiarena.defaultcontent.game.mode.steal.paper

import net.kyori.adventure.bossbar.BossBar
import net.kyori.adventure.bossbar.BossBar.Color
import net.kyori.adventure.text.Component
import net.kyori.adventure.text.Component.text
import net.kyori.adventure.text.format.NamedTextColor.*
import org.bukkit.entity.Player
import top.ourisland.creepersiarena.defaultcontent.game.mode.steal.config.StealModeConfig
import top.ourisland.creepersiarena.defaultcontent.game.mode.steal.rules.Stage
import top.ourisland.creepersiarena.defaultcontent.game.mode.steal.rules.StealEffect
import java.lang.ref.WeakReference
import java.util.*

internal class StealBossBars(
    private val config: StealModeConfig,
    private val world: StealWorldEffects,
    private val target: Int,
) {

    private enum class Kind {

        WAITING,
        TOUR,
        SELECTION,
        ROUND,
        CELEBRATION

    }

    private class Viewer(
        player: Player,
        val bar: BossBar
    ) {

        val owner = WeakReference(player)

    }

    private val viewers = mutableMapOf<UUID, Viewer>()
    private var kind: Kind? = null

    fun waiting(effect: StealEffect.WaitingUi, audience: List<Player>) {
        if (!effect.visible)
            return hide(Kind.WAITING)

        val counting = effect.seconds > 0
        val title = text("已准备 ", WHITE)
                .append(text(effect.ready, GREEN))
                .append(text(" / 需要 ", WHITE))
                .append(text(effect.required, if (counting) GREEN else RED))
        if (counting) {
            show(
                Kind.WAITING,
                audience,
                title.append(text("  开始倒计时 ", WHITE))
                        .append(text("${effect.seconds}s", YELLOW)),
                Color.GREEN,
                effect.seconds,
                config.startCountdownSeconds,
            )
        } else {
            show(
                Kind.WAITING,
                audience,
                title,
                Color.RED,
                effect.ready,
                maxOf(1, effect.required)
            )
        }
    }

    fun active(effect: StealEffect.Bar, audience: List<Player>) {
        val stage = effect.stage
        val seconds = stage.remaining
        val next = when (stage) {
            is Stage.Tour -> Kind.TOUR
            is Stage.Selection -> Kind.SELECTION
            is Stage.Playing -> Kind.ROUND
            is Stage.Intermission, is Stage.Final -> Kind.CELEBRATION
        }

        if (!effect.visible)
            return hide(next)

        when (stage) {
            is Stage.Tour -> show(
                next,
                audience,
                text("观察地图", GRAY),
                Color.WHITE,
                seconds,
                config.spectatorTourSeconds,
            )

            is Stage.Selection -> show(
                next,
                audience,
                text("选择职业", AQUA),
                Color.BLUE,
                seconds,
                config.chooseJobSeconds,
            )

            is Stage.Playing -> {
                val duration = config.timePerRoundSeconds
                val color = if (seconds <= maxOf(10, duration / 4)) Color.RED else Color.GREEN
                val title = text("已有 ", WHITE)
                        .append(text(effect.mined, RED))
                        .append(text(" / ", WHITE))
                        .append(text(target, RED))
                        .append(text(" 块红石矿被拆除  ", WHITE))
                        .append(text("${seconds}s", YELLOW))
                show(
                    next,
                    audience,
                    title,
                    color,
                    seconds,
                    duration
                )
            }

            is Stage.Intermission,
            is Stage.Final -> {
                val final = stage is Stage.Final
                val title = text(if (final) "最终庆祝" else "庆祝时刻", GOLD)
                val total = if (final) config.gameEndCelebrationSeconds
                else config.roundCelebrationSeconds
                show(
                    next,
                    audience,
                    title,
                    Color.YELLOW,
                    seconds,
                    total
                )
            }
        }
    }

    private fun show(
        next: Kind,
        audience: List<Player>,
        title: Component,
        color: Color,
        value: Int,
        maximum: Int,
    ) {
        if (kind != next) clear()
        kind = next
        val desired = audience.associateBy { it.uniqueId }
        (viewers.keys - desired.keys).forEach(::remove)
        val progress = (value.toFloat() / maximum).coerceIn(0f, 1f)
        for ((id, player) in desired) {
            val current = viewers[id]
            if (current?.owner?.get() !== player) {
                remove(id)
                val bar = BossBar.bossBar(
                    title,
                    progress,
                    color,
                    BossBar.Overlay.PROGRESS
                )
                viewers[id] = Viewer(player, bar)
                world.player(player) { it.showBossBar(bar) }
            } else {
                world.player(player) {
                    if (next != Kind.TOUR && next != Kind.SELECTION) current.bar.name(title)
                    current.bar.color(color).progress(progress)
                }
            }
        }
    }

    private fun remove(id: UUID) {
        val viewer = viewers.remove(id) ?: return
        val player = viewer.owner.get() ?: return
        world.player(player) { it.hideBossBar(viewer.bar) }
    }

    private fun hide(target: Kind) {
        if (kind == target) clear()
    }

    fun clear() {
        viewers.keys.toList().forEach(::remove)
        kind = null
    }

}
