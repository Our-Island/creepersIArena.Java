package top.ourisland.creepersiarena.core.command.handler.admin

import org.bukkit.command.BlockCommandSender
import org.bukkit.command.CommandSender
import org.bukkit.command.ProxiedCommandSender
import org.bukkit.entity.Entity
import top.ourisland.creepersiarena.core.bootstrap.BootstrapRuntime
import top.ourisland.creepersiarena.paper.api.PaperTasks
import top.ourisland.creepersiarena.paper.api.RegionTarget
import top.ourisland.creepersiarena.paper.api.Task
import top.ourisland.creepersiarena.paper.api.TaskResult

internal fun BootstrapRuntime.replyTo(sender: CommandSender): (Runnable) -> Unit {
    val tasks = requireService(PaperTasks::class.java)
    val schedule: (Runnable) -> Task = when (sender) {
        is ProxiedCommandSender -> return replyTo(sender.caller)
        is Entity -> { reply -> tasks.later(sender, { _, _ -> reply.run() }, null, 1) }
        is BlockCommandSender -> tasks.forBlock(sender)
        else -> { reply -> tasks.global(1, reply) }
    }
    return {
        schedule(it).completion().whenComplete { outcome, failure ->
            if (failure != null || outcome == TaskResult.REJECTED)
                log.error("Failed to deliver administrative reply", failure)
        }
    }
}

private fun PaperTasks.forBlock(sender: BlockCommandSender): (Runnable) -> Task {
    val target = with(sender.block) {
        RegionTarget(world.uid, x shr 4, z shr 4)
    }
    return { reply -> region(target, 1, reply) }
}
