package top.ourisland.creepersiarena.api.testsupport

import org.bukkit.configuration.file.YamlConfiguration
import top.ourisland.creepersiarena.api.config.IGameConfigView
import top.ourisland.creepersiarena.api.identity.CiaConfigPaths
import top.ourisland.creepersiarena.game.api.GameModeId

object TestGameConfigViews {

    @JvmStatic
    fun empty() =
        fromYaml(YamlConfiguration())

    @JvmStatic
    fun fromYaml(yaml: YamlConfiguration): IGameConfigView =
        object : IGameConfigView {

            override fun isModeDisabled(modeId: GameModeId) =
                yaml.getBoolean("game.modes.${CiaConfigPaths.section(modeId)}.disabled", false)

            override fun leaveDelaySeconds() =
                yaml.getInt("game.leave-delay-seconds", 0)

            override fun modeSection(modeId: GameModeId) =
                yaml.getConfigurationSection("game.modes.${CiaConfigPaths.section(modeId)}")

        }

}
