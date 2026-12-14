package top.ourisland.creepersiarena.api.region

@JvmRecord
data class Bounds2D(
    override val minX: Double,
    override val maxX: Double,
    override val minZ: Double,
    override val maxZ: Double
) : IBounds {

    companion object {

        @JvmStatic
        fun of(
            x1: Double, z1: Double,
            x2: Double, z2: Double
        ): Bounds2D =
            Bounds2D(
                minOf(x1, x2), maxOf(x1, x2),
                minOf(z1, z2), maxOf(z1, z2)
            )

    }

}
