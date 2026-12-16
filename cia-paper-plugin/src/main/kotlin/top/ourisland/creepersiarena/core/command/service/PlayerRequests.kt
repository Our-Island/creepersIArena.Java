package top.ourisland.creepersiarena.core.command.service

import org.bukkit.entity.Player
import org.slf4j.Logger
import top.ourisland.creepersiarena.core.command.message.CommandMessenger
import top.ourisland.creepersiarena.core.player.SessionRoster
import top.ourisland.creepersiarena.game.api.Outcome
import top.ourisland.creepersiarena.game.api.player.Member
import top.ourisland.creepersiarena.game.runtime.player.PlayerAction
import top.ourisland.creepersiarena.game.runtime.player.PlayerLifecycleManager
import top.ourisland.creepersiarena.game.runtime.player.RosterSnapshot
import top.ourisland.creepersiarena.paper.api.PaperTasks
import top.ourisland.creepersiarena.paper.api.TaskResult

internal class PlayerRequests(
    private val connections: PlayerLifecycleManager,
    private val roster: SessionRoster,
    private val tasks: PaperTasks,
    private val log: Logger,
    private val ready: () -> Boolean,
) {

    fun request(
        player: Player,
        action: PlayerAction,
        missing: () -> Unit,
        reply: (Member, RosterSnapshot<*>, Boolean) -> Unit,
    ) {
        val entry = roster.lookup(player) ?: return missing()
        val member = entry.member
        entry.submit(action).whenComplete { receipt, failure ->
            val task = tasks.later(player, { current, _ ->
                if (!ready() || !connections.current(member.connection)) return@later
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

}
