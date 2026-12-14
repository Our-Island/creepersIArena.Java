package top.ourisland.creepersiarena.api.region

import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test

class BoundsTest {

    @Test
    fun bounds2dNormalizesCoordinateOrder() {
        val bounds = Bounds2D.of(10.0, 30.0, -5.0, 7.0)

        assertEquals(-5.0, bounds.minX)
        assertEquals(10.0, bounds.maxX)
        assertEquals(7.0, bounds.minZ)
        assertEquals(30.0, bounds.maxZ)
        assertFalse(bounds.hasY())
    }

    @Test
    fun bounds3dNormalizesCoordinateOrderAndReportsY() {
        val bounds = Bounds3D.of(5.0, 100.0, -8.0, -2.0, 70.0, 20.0)

        assertEquals(-2.0, bounds.minX)
        assertEquals(5.0, bounds.maxX)
        assertEquals(70.0, bounds.minY)
        assertEquals(100.0, bounds.maxY)
        assertEquals(-8.0, bounds.minZ)
        assertEquals(20.0, bounds.maxZ)
        assertTrue(bounds.hasY())
    }

}
