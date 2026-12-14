package top.ourisland.creepersiarena.paper.adapter

import org.bukkit.configuration.ConfigurationSection
import top.ourisland.creepersiarena.api.ability.AbilityId
import top.ourisland.creepersiarena.api.ability.IAbilityConfigView
import top.ourisland.creepersiarena.api.config.StrictConfig

@JvmRecord
data class BukkitAbilityConfigView(
    override val id: AbilityId,
    override val section: ConfigurationSection?
) : IAbilityConfigView {

    override fun exists() =
        section != null

    override fun settingsSection(): ConfigurationSection? {
        val path = when (section) {
            null -> "ability.${id.asString()}"
            else -> section.currentPath
        }
        return StrictConfig.section(
            section,
            "settings",
            "$path.settings"
        )
    }

}
