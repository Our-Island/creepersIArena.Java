package top.ourisland.creepersiarena.api.region

@Suppress("INAPPLICABLE_JVM_NAME")
interface IBounds {

    @get:JvmName("minX")
    val minX: Double

    @get:JvmName("maxX")
    val maxX: Double

    @get:JvmName("minY")
    val minY: Double get() = missingY()

    @get:JvmName("maxY")
    val maxY: Double get() = missingY()

    @get:JvmName("minZ")
    val minZ: Double

    @get:JvmName("maxZ")
    val maxZ: Double

    fun hasY(): Boolean =
        false

    fun contains(x: Double, z: Double): Boolean =
        x in minX..maxX && z in minZ..maxZ

    fun contains(x: Double, y: Double, z: Double): Boolean =
        when {
            !hasY() -> contains(x, z)
            else -> x in minX..maxX && y in minY..maxY && z in minZ..maxZ
        }

    fun width(): Double =
        maxX - minX + 1

    fun depth(): Double =
        maxZ - minZ + 1

    fun height(): Double =
        if (hasY()) maxY - minY + 1 else 0.0

    fun centerX(): Double =
        (minX + maxX) / 2

    fun centerZ(): Double =
        (minZ + maxZ) / 2

    fun centerY(): Double =
        when {
            hasY() -> (minY + maxY) / 2
            else -> missingY()
        }

    private fun missingY(): Nothing =
        throw UnsupportedOperationException("This bounds has no Y dimension.")

}
