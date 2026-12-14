package top.ourisland.creepersiarena.api.region

import org.bukkit.Location
import org.bukkit.World

@Suppress("INAPPLICABLE_JVM_NAME")
interface IRegion<B : IBounds> {

    @get:JvmName("world")
    val world: World

    @get:JvmName("bounds")
    val bounds: B

    fun contains(loc: Location): Boolean {
        val source = loc.world ?: return false
        if (source.uid != world.uid) return false
        return bounds.contains(
            x = loc.blockX.toDouble(),
            y = loc.blockY.toDouble(),
            z = loc.blockZ.toDouble()
        )
    }

    fun clamp(loc: Location): Location =
        if (bounds.hasY()) clampXYZ(loc) else clampXZ(loc)

    fun clampXZ(loc: Location): Location = inWorld(loc).apply {
        x = Math.clamp(bounds.maxX, bounds.minX, blockX.toDouble()) + 0.5
        z = Math.clamp(bounds.maxZ, bounds.minZ, blockZ.toDouble()) + 0.5
    }

    fun clampXYZ(loc: Location): Location {
        if (!bounds.hasY()) throw UnsupportedOperationException("This region has no Y dimension.")
        return inWorld(loc).apply {
            x = Math.clamp(bounds.maxX, bounds.minX, blockX.toDouble()) + 0.5
            y = Math.clamp(bounds.maxY, bounds.minY, blockY.toDouble()) + 0.5
            z = Math.clamp(bounds.maxZ, bounds.minZ, blockZ.toDouble()) + 0.5
        }
    }

    fun center(): Location {
        if (!bounds.hasY())
            throw UnsupportedOperationException("2D region requires center(y).")
        return Location(
            world,
            bounds.centerX() + 0.5,
            bounds.centerY() + 0.5,
            bounds.centerZ() + 0.5
        )
    }

    fun center(y: Double) =
        Location(
            world,
            bounds.centerX() + 0.5,
            y,
            bounds.centerZ() + 0.5
        )

    private fun inWorld(loc: Location) =
        loc.clone().also {
            if (it.world?.uid != world.uid)
                it.world = world
        }

}

@JvmRecord
data class Region2D(
    override val world: World,
    override val bounds: Bounds2D
) : IRegion<Bounds2D>

@JvmRecord
data class Region3D(
    override val world: World,
    override val bounds: Bounds3D
) : IRegion<Bounds3D>
