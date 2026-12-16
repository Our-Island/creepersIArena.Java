package top.ourisland.creepersiarena.defaultcontent.game.mode.steal.config

import org.bukkit.configuration.file.YamlConfiguration
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import top.ourisland.creepersiarena.paper.api.BukkitArenaConfigView

class StealArenaConfigTest {

    @Test
    fun readsFinalCuboidAndTourPointSchema() {
        val yaml = YamlConfiguration()
        yaml.set(
            "settings.redstone-blocks",
            listOf(
                mapOf("from" to listOf(1, 64, 1), "to" to listOf(2, 64, 1)),
                mapOf(
                    "from" to listOf(10, 65, 10),
                    "to" to listOf(10, 65, 10),
                ),
            ),
        )
        yaml.set(
            "settings.selection-barriers",
            listOf(
                mapOf("from" to listOf(3, 66, 3), "to" to listOf(3, 66, 3)),
            ),
        )
        yaml.set(
            "settings.tour.points",
            listOf(
                mapOf(
                    "location" to listOf(4, 67, 4, 90, 20),
                    "message" to "观察地图",
                ),
            ),
        )
        val config = StealArenaConfig.from(
            BukkitArenaConfigView(yaml.getConfigurationSection("settings")),
        )
        assertEquals(2, config.redstoneBlocks.size)
        assertEquals(3, config.redstoneTargetCount)
        assertEquals(1, config.selectionBarriers.size)
        assertEquals(1, config.tourPoints.size)
        assertEquals(
            90.0f,
            config.tourPoints.first().location.yaw,
        )
    }

    @Test
    fun rejectsUnpublishedLegacyCuboidShape() {
        val yaml = YamlConfiguration()
        yaml.set(
            "settings.redstone-blocks",
            listOf(listOf(listOf(1, 64, 1), listOf(2, 64, 1))),
        )
        assertThrows<IllegalArgumentException> {
            StealArenaConfig.from(
                BukkitArenaConfigView(yaml.getConfigurationSection("settings")),
            )
        }
    }

    @Test
    fun missingSectionReturnsEmptyBlockList() {
        val config = StealArenaConfig.from(BukkitArenaConfigView(null))
        assertTrue(config.redstoneBlocks.isEmpty())
    }

}
