package top.ourisland.creepersiarena.core.model

import org.bukkit.configuration.file.YamlConfiguration
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test
import top.ourisland.creepersiarena.core.config.model.GlobalConfig
import top.ourisland.creepersiarena.game.api.GameModeId

class GlobalConfigTest {

    @Test
    fun readsModeSectionsFromCanonicalSchemaOnly() {
        val yaml = YamlConfiguration()
        yaml.set("game.modes.cia.battle.max-team", 4)
        yaml.set("game.disabled-modes", listOf("cia:steal"))
        yaml.set("game.leave-delay-seconds", 8)
        val config = GlobalConfig.fromYaml(yaml)
        assertEquals(
            4,
            config.modeInt(GameModeId.parse("cia:battle"), "max-team", 0),
        )
        assertEquals(
            0,
            config.modeInt(GameModeId.parse("custom:mode"), "special-value", 0),
        )
        assertTrue(config.isModeDisabled(GameModeId.parse("cia:steal")))
        assertEquals(8, config.leaveDelaySeconds())
    }

    @Test
    fun leaveDelayIsNeverNegative() {
        val yaml = YamlConfiguration()
        yaml.set("game.leave-delay-seconds", -5)
        assertThrows(
            IllegalArgumentException::class.java,
            { GlobalConfig.fromYaml(yaml) },
        )
    }

}
