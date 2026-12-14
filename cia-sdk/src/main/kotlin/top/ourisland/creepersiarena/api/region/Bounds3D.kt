package top.ourisland.creepersiarena.api.region

@JvmRecord
data class Bounds3D(
    override val minX: Double,
    override val maxX: Double,
    override val minY: Double,
    override val maxY: Double,
    override val minZ: Double,
    override val maxZ: Double
) : IBounds {

    override fun hasY(): Boolean =
        true

    companion object {

        @JvmStatic
        fun of(
            x1: Double, y1: Double, z1: Double,
            x2: Double, y2: Double, z2: Double
        ): Bounds3D =
            Bounds3D(
                minOf(x1, x2), maxOf(x1, x2),
                minOf(y1, y2), maxOf(y1, y2),
                minOf(z1, z2), maxOf(z1, z2)
            )

    }

}
