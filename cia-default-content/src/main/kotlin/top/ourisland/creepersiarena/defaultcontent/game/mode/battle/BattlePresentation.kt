package top.ourisland.creepersiarena.defaultcontent.game.mode.battle

import net.kyori.adventure.bossbar.BossBar
import net.kyori.adventure.text.Component
import net.kyori.adventure.text.Component.text
import net.kyori.adventure.text.format.NamedTextColor.*
import org.bukkit.Bukkit
import top.ourisland.creepersiarena.api.game.flow.action.GameAction
import top.ourisland.creepersiarena.defaultcontent.DefaultContentAbilities.BATTLE_PROGRESS_FEEDBACK
import top.ourisland.creepersiarena.defaultcontent.DefaultContentAbilityChecks.enabled
import java.util.*

internal class BattlePresentation(private val match: BattleMatch) {

    private val viewers = mutableSetOf<UUID>()
    private var bar: BossBar? = null
    private val target = match.config.mapProgressTarget
    private val separator = text(" | ", DARK_GRAY)
    private val arena get() = match.session.arena().id().value()

    fun render(effect: BattleEffect, score: BattleScore): GameAction? {
        when (effect) {
            is BattleEffect.Feedback ->
                feedback(effect)

            BattleEffect.ShowBar ->
                update(score)

            BattleEffect.HideBar ->
                hide()

            BattleEffect.Announce ->
                return GameAction.Broadcast(
                    text(
                        "Battle map progress target reached, but automatic rotation is disabled: ",
                        YELLOW
                    )
                            .append(text(arena, GOLD))
                            .append(separator)
                            .append(summary(score))
                )

            BattleEffect.Result ->
                return GameAction.Broadcast(
                    text("Battle map complete: ", GOLD)
                            .append(text(arena, YELLOW))
                            .append(separator)
                            .append(summary(score))
                )

            BattleEffect.ReturnToHub ->
                return GameAction.ToHub(match.session.players())

            BattleEffect.Rotate ->
                return GameAction.RotateArena("battle map progress reached")
        }
        return null
    }

    private fun feedback(effect: BattleEffect.Feedback) {
        val player = Bukkit.getPlayer(effect.player) ?: return
        val show = enabled(
            match.runtime,
            match.session,
            player,
            BATTLE_PROGRESS_FEEDBACK,
            "BATTLE",
            "battle_progress_feedback"
        )
        if (!show)
            return
        player.sendActionBar(
            text("Battle progress ", RED)
                    .append(text(effect.progress, WHITE))
                    .append(text("/", GRAY))
                    .append(text(target, WHITE))
        )
    }

    private fun summary(score: BattleScore): Component {
        val teams = (1..match.config.maxTeam).filter { score.killsFor(it) > 0 }
        if (teams.isEmpty()) return text("no kills recorded", GRAY)
        val out = text()
        teams.forEachIndexed { index, team ->
            if (index > 0)
                out.append(text(" / ", GRAY))
            out.append(text("Team $team ", GRAY))
                    .append(text(score.killsFor(team), WHITE))
        }
        return out.build()
    }

    private fun update(score: BattleScore) {
        val title = text("Battle", RED)
                .append(separator)
                .append(text(arena, YELLOW))
                .append(separator)
                .append(text(score.progress, WHITE))
                .append(text("/", GRAY))
                .append(text(target, WHITE))
                .append(separator)
                .append(summary(score))
        val progress = (score.progress.toFloat() / target).coerceIn(0f, 1f)
        val current = bar?.name(title)?.progress(progress)
            ?: BossBar.bossBar(title, progress, BossBar.Color.RED, BossBar.Overlay.PROGRESS)
        bar = current
        val desired = match.session.players().filterTo(mutableSetOf()) { id ->
            val player = Bukkit.getPlayer(id) ?: return@filterTo false
            if (match.fighter(player) == null) return@filterTo false
            player.showBossBar(current)
            true
        }
        for (id in viewers - desired) Bukkit.getPlayer(id)?.hideBossBar(current)
        viewers.retainAll(desired)
        viewers.addAll(desired)
    }

    private fun hide() {
        val current = bar ?: return
        viewers.forEach { Bukkit.getPlayer(it)?.hideBossBar(current) }
        viewers.clear()
        bar = null
    }

}
