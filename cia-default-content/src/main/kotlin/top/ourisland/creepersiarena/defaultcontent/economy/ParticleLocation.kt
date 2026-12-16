package top.ourisland.creepersiarena.defaultcontent.economy

import org.bukkit.Bukkit
import org.bukkit.Location
import org.bukkit.configuration.ConfigurationSection
import top.ourisland.creepersiarena.api.config.StrictConfig

internal data class ParticleLocation(
    val worldName: String,
    val x: Double,
    val y: Double,
    val z: Double
) {

    fun resolve(): Location? =
        Bukkit.getWorld(worldName)?.let { Location(it, x, y, z) }

}

internal fun ConfigurationSection.particleLocation(path: String, defaultY: Int): ParticleLocation {
    val world = StrictConfig.string(
        this,
        "world",
        "world",
        "$path.world"
    )
    require(!world.isNullOrBlank()) { "Invalid value at $path.world: expected non-blank string" }
    val values = StrictConfig.list(
        this,
        "location",
        listOf(0, defaultY, 0),
        "$path.location"
    )
    require(values.size == 3) { "Invalid value at $path.location: expected exactly 3 numbers" }

    fun coordinate(index: Int): Double {
        val value = values[index]
        require(value is Number && value.toDouble().isFinite()) {
            "Invalid value at $path.location[$index]: expected finite number, got $value"
        }
        return value.toDouble()
    }

    return ParticleLocation(
        world,
        coordinate(0),
        coordinate(1),
        coordinate(2)
    )
}
