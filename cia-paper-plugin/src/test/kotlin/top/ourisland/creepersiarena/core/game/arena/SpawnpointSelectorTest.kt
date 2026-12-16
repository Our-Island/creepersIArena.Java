package top.ourisland.creepersiarena.core.game.arena

import org.bukkit.Location
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test
import top.ourisland.creepersiarena.api.config.IArenaConfigView
import top.ourisland.creepersiarena.api.game.arena.ArenaInstance
import top.ourisland.creepersiarena.api.region.Bounds2D
import top.ourisland.creepersiarena.api.region.Region2D
import top.ourisland.creepersiarena.api.testsupport.TestBukkit.world
import top.ourisland.creepersiarena.game.api.ArenaId
import top.ourisland.creepersiarena.game.api.GameModeId

class SpawnpointSelectorTest {

    @Test
    fun randomAndGroupSelectionReturnClonesAndHandleMissingGroups() {
        val selector = SpawnpointSelector()
        val first = Location(null, 1.0, 64.0, 1.0)
        val second = Location(null, 2.0, 64.0, 2.0)
        val random = selector.pickRandom(listOf(first, second))
        assertNotNull(random)
        assertFalse(
            random === first || random === second,
            "spawnpoints must be cloned before returning",
        )
        assertNull(selector.pickRandom(listOf()))
        val arena = ArenaInstance(
            ArenaId("arena"),
            "arena.name",
            GameModeId.parse("cia:battle"),
            Location(null, 0.0, 64.0, 0.0),
            Region2D(world(), Bounds2D.of(0.0, 0.0, 10.0, 10.0)),
            listOf(),
            mapOf(),
            mapOf("red" to listOf(first)),
            IArenaConfigView.EMPTY,
        )
        val red = selector.pickGroupFirst(arena, "red")
        assertEquals(first, red)
        assertNotSame(first, red)
        assertNull(selector.pickGroupFirst(arena, "blue"))
        assertNull(selector.pickGroupFirst(null, "red"))
        assertNull(selector.pickGroupFirst(arena, null))
    }

}
