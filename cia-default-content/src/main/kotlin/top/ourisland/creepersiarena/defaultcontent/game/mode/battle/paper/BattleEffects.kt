package top.ourisland.creepersiarena.defaultcontent.game.mode.battle.paper

import net.kyori.adventure.bossbar.BossBar
import org.bukkit.Bukkit
import org.bukkit.entity.Player
import top.ourisland.creepersiarena.defaultcontent.game.mode.battle.rules.BattleDisplay
import top.ourisland.creepersiarena.defaultcontent.game.mode.battle.rules.BattleEffect
import top.ourisland.creepersiarena.defaultcontent.game.mode.battle.rules.BattleProgress
import top.ourisland.creepersiarena.extension.api.EffectBinding
import top.ourisland.creepersiarena.game.api.GameSessionId
import top.ourisland.creepersiarena.game.api.player.Connection
import top.ourisland.creepersiarena.game.api.player.SessionData
import top.ourisland.creepersiarena.paper.api.Msg
import top.ourisland.creepersiarena.paper.api.PaperTasks
import top.ourisland.creepersiarena.paper.api.TaskResult
import java.util.concurrent.CompletableFuture
import java.util.concurrent.ConcurrentHashMap

internal class BattleEffects(
    private val deliver: (Connection, (Player) -> Unit) -> CompletableFuture<Void>,
) {

    constructor(
        tasks: PaperTasks,
        sessions: SessionData
    ) : this({ viewer, action ->
        val id = viewer.player.value
        val task = tasks.entity(id, 1) {
            if (sessions.current(viewer.player) != viewer) return@entity
            Bukkit.getPlayer(id)?.takeIf { it.isOnline }?.let(action)
        }

        task.completion().thenAccept {
            check(it == TaskResult.COMPLETED || it == TaskResult.RETIRED) {
                "Battle display for $viewer ended with $it"
            }
        }.toCompletableFuture()
    })

    private val bars = ConcurrentHashMap<GameSessionId, MutableMap<Connection, BossBar>>()

    val bindings = listOf(
        EffectBinding(BattleProgress::class.java) { _, effect ->
            progress(effect).thenApply { null }
        },
        EffectBinding(BattleDisplay::class.java) { id, effect ->
            display(id.session, effect).thenApply { null }
        },
    )

    fun progress(effect: BattleProgress): CompletableFuture<Void> {
        val recipient = effect.recipient
        return deliver(Connection(recipient.player, recipient.connection)) {
            it.sendActionBar(progressMessage(effect.progress, effect.target))
        }
    }

    fun clear(session: GameSessionId): CompletableFuture<Void> {
        val removed = bars.remove(session)
            ?: return CompletableFuture.completedFuture(null)
        return all(removed.map { (viewer, bar) -> deliver(viewer) { it.hideBossBar(bar) } })
    }

    fun display(session: GameSessionId, effect: BattleDisplay): CompletableFuture<Void> {
        val board = BattleBoard(
            effect.arena.value,
            effect.target,
            effect.teams,
            effect.score
        )
        return when (effect.action) {
            BattleEffect.HideBar -> clear(session)
            BattleEffect.ShowBar -> update(session, effect.audience, board)
            BattleEffect.Result,
            BattleEffect.Announce -> {
                val message = when (effect.action) {
                    BattleEffect.Result -> board.result()
                    else -> board.announcement()
                }
                all(effect.audience.map { viewer -> deliver(viewer) { Msg.send(it, message) } })
            }
        }
    }

    private fun update(
        session: GameSessionId,
        audience: Set<Connection>,
        board: BattleBoard,
    ): CompletableFuture<Void> {
        val current = bars.computeIfAbsent(session) { ConcurrentHashMap() }
        val title = board.title()
        val updates = (current.keys - audience).map { viewer ->
            val bar = current.remove(viewer)
                ?: return@map CompletableFuture.completedFuture(null)
            deliver(viewer) { it.hideBossBar(bar) }
        }
        val visible = audience.map { viewer ->
            deliver(viewer) { player ->
                val bar = current.getOrPut(viewer) {
                    BossBar.bossBar(
                        title,
                        board.progress,
                        BossBar.Color.RED,
                        BossBar.Overlay.PROGRESS
                    )
                }
                bar.name(title).progress(board.progress)
                player.showBossBar(bar)
            }
        }
        return all(updates + visible)
    }

    private fun all(work: List<CompletableFuture<*>>) =
        CompletableFuture.allOf(*work.toTypedArray())

}
