package top.ourisland.creepersiarena.defaultcontent.game.mode.battle.paper

import net.kyori.adventure.text.Component
import net.kyori.adventure.text.Component.text
import net.kyori.adventure.text.format.NamedTextColor.*
import top.ourisland.creepersiarena.defaultcontent.game.mode.battle.rules.BattleScore

internal fun progressMessage(progress: Int, target: Int) =
    text("Battle progress ", RED)
            .append(text(progress, WHITE))
            .append(text("/", GRAY))
            .append(text(target, WHITE))

internal class BattleBoard(
    private val arena: String,
    private val target: Int,
    private val teams: Int,
    private val score: BattleScore,
) {

    private val separator = text(" | ", DARK_GRAY)
    val progress = (score.progress.toFloat() / target).coerceIn(0f, 1f)

    fun announcement() =
        text("Battle map progress target reached, but automatic rotation is disabled: ", YELLOW)
                .append(text(arena, GOLD))
                .append(separator)
                .append(summary())

    fun result() =
        text("Battle map complete: ", GOLD)
                .append(text(arena, YELLOW))
                .append(separator)
                .append(summary())

    fun title() =
        text("Battle", RED)
                .append(separator)
                .append(text(arena, YELLOW))
                .append(separator)
                .append(text(score.progress, WHITE))
                .append(text("/", GRAY))
                .append(text(target, WHITE))
                .append(separator)
                .append(summary())

    private fun summary(): Component {
        val ranked = (1..teams).filter { score.killsFor(it) > 0 }
        if (ranked.isEmpty()) return text("no kills recorded", GRAY)
        val out = text()
        ranked.forEachIndexed { index, team ->
            if (index > 0)
                out.append(text(" / ", GRAY))
            out.append(text("Team $team ", GRAY))
                    .append(text(score.killsFor(team), WHITE))
        }
        return out.build()
    }

}
