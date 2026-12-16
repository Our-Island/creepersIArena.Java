package top.ourisland.creepersiarena.core.game.lobby

import org.bukkit.Location

data class EntryZone(
    val timeMs: Long,
    val minX: Double,
    val minY: Double,
    val minZ: Double,
    val maxX: Double,
    val maxY: Double,
    val maxZ: Double,
) {

    operator fun contains(loc: Location?): Boolean {
        if (loc == null) return false
        return loc.x in minX..maxX
                && loc.y in minY..maxY
                && loc.z in minZ..maxZ
    }

    companion object {

        fun of(
            timeMs: Long,
            x1: Double,
            y1: Double,
            z1: Double,
            x2: Double,
            y2: Double,
            z2: Double,
        ): EntryZone {
            val minX = minOf(x1, x2)
            val minY = minOf(y1, y2)
            val minZ = minOf(z1, z2)
            val maxX = maxOf(x1, x2)
            val maxY = maxOf(y1, y2)
            val maxZ = maxOf(z1, z2)
            return EntryZone(timeMs, minX, minY, minZ, maxX, maxY, maxZ)
        }
    }

}
