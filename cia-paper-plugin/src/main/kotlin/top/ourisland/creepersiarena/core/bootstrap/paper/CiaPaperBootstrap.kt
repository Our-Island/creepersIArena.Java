package top.ourisland.creepersiarena.core.bootstrap.paper

import io.papermc.paper.plugin.bootstrap.BootstrapContext
import io.papermc.paper.plugin.bootstrap.PluginBootstrap
import io.papermc.paper.plugin.bootstrap.PluginProviderContext
import top.ourisland.creepersiarena.CreepersIArena

@Suppress("UnstableApiUsage")
class CiaPaperBootstrap : PluginBootstrap {

    override fun bootstrap(context: BootstrapContext) {
        context.logger.info("Bootstrapping creepersIArena as a Paper plugin...")
    }

    override fun createPlugin(context: PluginProviderContext) = CreepersIArena()

}
