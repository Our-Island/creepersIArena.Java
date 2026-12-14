package top.ourisland.creepersiarena.core.command.service

import org.bukkit.entity.Player
import top.ourisland.creepersiarena.core.bootstrap.BootstrapRuntime
import top.ourisland.creepersiarena.core.command.message.CommandMessenger
import top.ourisland.creepersiarena.core.game.SessionRoster
import top.ourisland.creepersiarena.extension.runtime.ExtensionRuntime
import top.ourisland.creepersiarena.game.api.Outcome
import top.ourisland.creepersiarena.game.api.player.Member
import top.ourisland.creepersiarena.game.runtime.player.PlayerAction
import top.ourisland.creepersiarena.game.runtime.player.RosterSnapshot
import top.ourisland.creepersiarena.paper.api.PaperTasks
import top.ourisland.creepersiarena.paper.api.TaskResult

internal fun BootstrapRuntime.request(
    player: Player,
    action: PlayerAction,
    missing: () -> Unit,
    reply: (Member, RosterSnapshot<*>, Boolean) -> Unit,
) {
    val runtime = requireService(ExtensionRuntime::class.java)
    val entry = requireService(SessionRoster::class.java).lookup(player) ?: return missing()
    val member = entry.member
    val tasks = requireService(PaperTasks::class.java)
    entry.submit(action).whenComplete { receipt, failure ->
        val task = tasks.later(player, { current, _ ->
            if (!runtime.connections.current(member.connection)) return@later
            when (receipt?.outcome) {
                Outcome.ACCEPTED -> reply(member, entry.roster, true)
                Outcome.REJECTED -> reply(member, entry.roster, false)
                else -> {
                    log.warn("Player request {} failed: {}", action, receipt, failure)
                    CommandMessenger().warn(current, "Game state changed. Please try again.")
                }
            }
        }, null, 1)
        task.completion().whenComplete { result, error ->
            if (error != null || result == TaskResult.REJECTED)
                log.error("Failed to deliver reply for {}", action, error)
        }
    }
}
