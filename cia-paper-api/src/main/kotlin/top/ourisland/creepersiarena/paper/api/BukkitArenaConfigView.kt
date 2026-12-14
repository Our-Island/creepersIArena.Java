package top.ourisland.creepersiarena.paper.api

import org.bukkit.configuration.ConfigurationSection
import top.ourisland.creepersiarena.api.config.IArenaConfigView

class BukkitArenaConfigView(
    private val section: ConfigurationSection?
) : IArenaConfigView {

    override fun section() = section

}
