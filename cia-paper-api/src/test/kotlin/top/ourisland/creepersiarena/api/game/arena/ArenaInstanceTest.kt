package top.ourisland.creepersiarena.api.game.arena

import org.bukkit.Location
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import top.ourisland.creepersiarena.api.config.IArenaConfigView
import top.ourisland.creepersiarena.api.region.Bounds2D
import top.ourisland.creepersiarena.api.region.Region2D
import top.ourisland.creepersiarena.api.testsupport.TestBukkit
import top.ourisland.creepersiarena.game.api.ArenaId
import top.ourisland.creepersiarena.game.api.GameModeId

class ArenaInstanceTest {

    private fun arena(anchor: Location, groups: Map<String, List<Location>>) =
        ArenaInstance(
            ArenaId("arena-one"),
            "cia.arena.one",
            GameModeId.parse("cia:battle"),
            anchor,
            Region2D(TestBukkit.world(), Bounds2D.of(0.0, 0.0, 10.0, 10.0)),
            emptyList(),
            emptyMap(),
            groups,
            IArenaConfigView.EMPTY
        )

    @Test
    fun normalizesSpawnGroupNamesAndReturnsClones() {
        val anchor = Location(null, 0.0, 64.0, 0.0)
        val redSpawn = Location(null, 10.0, 65.0, 10.0)
        val blueSpawn = Location(null, -10.0, 65.0, -10.0)
        val groups = linkedMapOf(
            " Red " to listOf(redSpawn),
            "BLUE" to listOf(blueSpawn)
        )
        val arena = arena(anchor, groups)

        assertEquals(listOf(redSpawn), arena.spawnGroup("red"))
        assertEquals(listOf(blueSpawn), arena.spawnGroup(" blue "))
        assertTrue(arena.spawnGroup("missing").isEmpty())
        assertNotSame(anchor, arena.anchor)

        redSpawn.x = 99.0
        groups["green"] = listOf(Location(null, 5.0, 65.0, 5.0))
        assertEquals(10.0, arena.spawnGroup("red").first().x)
        assertTrue(arena.spawnGroup("green").isEmpty())

        val returnedSpawn = arena.spawnGroup("red").first()
        returnedSpawn.x = 77.0
        assertEquals(10.0, arena.spawnGroup("red").first().x)
        assertThrows<UnsupportedOperationException> { (arena.spawnGroup("red") as MutableList).clear() }
        assertThrows<UnsupportedOperationException> { (arena.spawnGroups as MutableMap).clear() }

        val fallback = arena.firstSpawnOrAnchor("missing")
        assertNotSame(anchor, fallback)
        assertEquals(anchor, fallback)
    }

    @Test
    fun rejectsSpawnGroupsThatCollideAfterNormalization() {
        val groups = linkedMapOf(
            "Red" to listOf(Location(null, 1.0, 65.0, 1.0)),
            " red " to listOf(Location(null, 2.0, 65.0, 2.0))
        )

        assertThrows<IllegalArgumentException> {
            arena(Location(null, 0.0, 64.0, 0.0), groups)
        }
    }

}
