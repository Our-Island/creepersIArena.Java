package top.ourisland.creepersiarena.core.game.lobby

import org.bukkit.Location
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test

class EntryZoneTest {

    @Test
    fun normalizesBoundsAndChecksInclusiveContainment() {
        val zone = EntryZone.of(3000, 10.0, 70.0, 10.0, 0.0, 60.0, 0.0)
        assertEquals(0.0, zone.minX)
        assertEquals(60.0, zone.minY)
        assertEquals(0.0, zone.minZ)
        assertEquals(10.0, zone.maxX)
        assertEquals(70.0, zone.maxY)
        assertEquals(10.0, zone.maxZ)
        assertTrue(zone.contains(Location(null, 0.0, 60.0, 0.0)))
        assertTrue(zone.contains(Location(null, 5.0, 65.0, 5.0)))
        assertTrue(zone.contains(Location(null, 10.0, 70.0, 10.0)))
        assertFalse(zone.contains(Location(null, -0.01, 65.0, 5.0)))
        assertFalse(zone.contains(Location(null, 5.0, 70.01, 5.0)))
        assertFalse(zone.contains(null))
    }

}
