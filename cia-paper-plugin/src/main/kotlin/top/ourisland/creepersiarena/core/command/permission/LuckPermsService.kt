package top.ourisland.creepersiarena.core.command.permission

import net.luckperms.api.LuckPermsProvider
import org.bukkit.plugin.Plugin
import org.slf4j.Logger

internal object LuckPermsService {

    fun tryLoad(plugin: Plugin, log: Logger) {
        if (!plugin.server.pluginManager.isPluginEnabled("LuckPerms")) return
        try {
            LuckPermsProvider.get()
            log.info("[LuckPerms] Hooked API.")
        } catch (failure: IllegalStateException) {
            log.warn("[LuckPerms] Plugin present but API not available yet: {}", failure.message)
        }
    }

}
