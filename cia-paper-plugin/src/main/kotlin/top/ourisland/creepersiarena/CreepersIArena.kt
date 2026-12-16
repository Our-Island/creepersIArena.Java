package top.ourisland.creepersiarena

import org.bukkit.plugin.java.JavaPlugin
import top.ourisland.creepersiarena.core.bootstrap.PluginBootstrap
import top.ourisland.creepersiarena.paper.adapter.PaperScheduler
import top.ourisland.creepersiarena.paper.api.PaperTasks

class CreepersIArena : JavaPlugin(), PaperTasks.Provider {

    private val bootstrap = PluginBootstrap()
    private var scheduler: PaperScheduler? = null

    override fun tasks() =
        checkNotNull(scheduler)

    override fun onEnable() {
        val tasks = PaperScheduler(this)
        scheduler = tasks
        try {
            bootstrap.enable(this, tasks)
        } catch (failure: Throwable) {
            scheduler = null
            throw failure
        }
    }

    override fun onDisable() =
        try {
            bootstrap.disable()
        } finally {
            scheduler = null
        }

    fun onReload() {
        bootstrap.reload()
    }

}
