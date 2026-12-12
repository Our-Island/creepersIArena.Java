package top.ourisland.creepersiarena.paper.api

import org.bukkit.entity.Entity
import org.bukkit.plugin.Plugin
import top.ourisland.creepersiarena.game.api.ServerTickSource
import java.util.function.BiConsumer

interface PaperTasks : Scheduler, ServerTickSource {

    interface Provider {

        fun tasks(): PaperTasks

    }

    override fun repeatTicks(
        initial: Long,
        period: Long,
        action: Runnable
    ): Task

    fun <E : Entity> later(
        entity: E,
        action: BiConsumer<E, Task>,
        retired: Runnable?,
        delay: Long,
    ): Task

    fun <E : Entity> repeating(
        entity: E,
        action: BiConsumer<E, Task>,
        retired: Runnable?,
        delay: Long,
        period: Long,
    ): Task

    companion object {

        @JvmStatic
        fun of(plugin: Plugin): PaperTasks =
            (plugin as Provider).tasks()

    }

}
