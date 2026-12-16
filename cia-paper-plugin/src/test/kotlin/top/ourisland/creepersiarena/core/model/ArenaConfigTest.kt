package top.ourisland.creepersiarena.core.model

import org.bukkit.configuration.file.YamlConfiguration
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test
import top.ourisland.creepersiarena.core.config.model.ArenaConfig
import top.ourisland.creepersiarena.game.api.ArenaId

class ArenaConfigTest {

    @Test
    fun readsGenericArenaEnvelopeWithNamedSpawnGroupsAndSettings() {
        val yaml = YamlConfiguration()
        yaml.set("arena.hall.name", "cia.arena.hall")
        yaml.set("arena.hall.mode", "cia:steal")
        yaml.set("arena.hall.location", listOf(10, 64, 20))
        yaml.set("arena.hall.range.from", listOf(100, 200))
        yaml.set("arena.hall.range.to", listOf(-50, -80))
        yaml.set(
            "arena.hall.spawns.red",
            listOf(listOf(1, 64, 1), listOf(2, 64, 2)),
        )
        yaml.set("arena.hall.spawns.blue", listOf(9, 64, 9))
        yaml.set(
            "arena.hall.settings.redstone-blocks",
            listOf(listOf(5, 65, 5)),
        )
        val config = ArenaConfig.fromYaml(yaml)
        val hall = requireNotNull(config.get(ArenaId("hall")))
        assertNotNull(hall)
        assertEquals("cia:steal", hall.type.asString())
        assertEquals(10, hall.location.x)
        assertEquals(-50, hall.range.minX)
        assertEquals(-80, hall.range.minZ)
        assertEquals(100, hall.range.maxX)
        assertEquals(200, hall.range.maxZ)
        assertEquals(2, hall.spawnGroups.getValue("red").size)
        assertEquals(9, hall.spawnGroups.getValue("blue").first().x)
        assertTrue(requireNotNull(hall.settings).isList("redstone-blocks"))
    }

}
