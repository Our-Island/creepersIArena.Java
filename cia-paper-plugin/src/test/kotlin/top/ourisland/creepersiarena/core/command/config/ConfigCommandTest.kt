package top.ourisland.creepersiarena.core.command.config

import org.bukkit.configuration.file.YamlConfiguration
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test

class ConfigCommandTest {

    @Test
    fun refusesToWriteMissingNodesUnlessCreationWasExplicitlyRequested() {
        val failure = assertThrows(
            IllegalArgumentException::class.java,
            {
                ConfigWriteGuard.validateWrite(
                    node = "game.new-option",
                    exists = false,
                    section = false,
                    create = false
                )
            },
        )
        assertTrue(failure.message.orEmpty().contains("--create"))
        assertDoesNotThrow {
            ConfigWriteGuard.validateWrite(
                node = "game.new-option",
                exists = false,
                section = false,
                create = true
            )
        }
    }

    @Test
    fun refusesToOverwriteConfigurationSections() {
        val yaml = YamlConfiguration()
        val section = yaml.createSection("game")
        assertThrows(
            IllegalArgumentException::class.java,
            {
                ConfigWriteGuard.validateWrite(
                    node = "game",
                    exists = true,
                    section = true,
                    create = false
                )
            },
        )
        assertThrows(
            IllegalArgumentException::class.java,
            { ConfigWriteGuard.coerceValue(section, "false") },
        )
    }

    @Test
    fun preservesExistingNodeTypesWhenCoercingValues() {
        assertEquals(true, ConfigWriteGuard.coerceValue(false, "on"))
        assertEquals(42, ConfigWriteGuard.coerceValue(1, "42"))
        assertEquals(6L, ConfigWriteGuard.coerceValue(1L, "6"))
        assertEquals(
            2.5,
            (ConfigWriteGuard.coerceValue(1.0, "2.5") as Double),
            0.0001,
        )
        assertEquals(
            listOf("one", 2, true),
            ConfigWriteGuard.coerceValue(listOf("old"), "[one, 2, true]"),
        )
        assertEquals(
            "two words",
            ConfigWriteGuard.coerceValue("old", "'two words'"),
        )
    }

    @Test
    fun rejectsInvalidTypedValuesAndBlankNodes() {
        assertThrows(
            IllegalArgumentException::class.java,
            { ConfigWriteGuard.coerceValue(1, "1.5") },
        )
        assertThrows(
            IllegalArgumentException::class.java,
            { ConfigWriteGuard.coerceValue(listOf("old"), "one, two") },
        )
        assertThrows(
            IllegalArgumentException::class.java,
            {
                ConfigWriteGuard.validateWrite(
                    node = "  ",
                    exists = true,
                    section = false,
                    create = false
                )
            },
        )
        assertNull(ConfigWriteGuard.normalizeNode(" \t "))
        assertEquals(
            "game.option",
            ConfigWriteGuard.normalizeNode(" game.option "),
        )
    }

}
