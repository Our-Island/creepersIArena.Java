package top.ourisland.creepersiarena.core.command.handler.admin

import org.bukkit.command.BlockCommandSender
import org.bukkit.command.CommandSender
import org.bukkit.command.ProxiedCommandSender
import org.bukkit.entity.Entity
import org.slf4j.Logger
import top.ourisland.creepersiarena.paper.api.PaperTasks
import top.ourisland.creepersiarena.paper.api.RegionTarget
import top.ourisland.creepersiarena.paper.api.Task
import top.ourisland.creepersiarena.paper.api.TaskResult

internal class AdminReplies(
    private val tasks: PaperTasks,
    private val log: Logger,
    private val ready: () -> Boolean,
) {

    fun replyTo(sender: CommandSender): (() -> Unit) -> Unit {
        val schedule: (() -> Unit) -> Task = when (sender) {
            is ProxiedCommandSender -> return replyTo(sender.caller)
            is Entity -> { reply -> tasks.later(sender, { _, _ -> reply() }, null, 1) }
            is BlockCommandSender -> tasks.forBlock(sender)
            else -> { reply -> tasks.global(1, reply) }
        }
        return { action ->
            schedule { if (ready()) action() }.completion().whenComplete { outcome, failure ->
                if (failure != null || outcome == TaskResult.REJECTED)
                    log.error("Failed to deliver administrative reply", failure)
            }
        }
    }

    private fun PaperTasks.forBlock(sender: BlockCommandSender): (() -> Unit) -> Task {
        val target = with(sender.block) {
            RegionTarget(world.uid, x shr 4, z shr 4)
        }
        return { reply -> region(target, 1, reply) }
    }

}
