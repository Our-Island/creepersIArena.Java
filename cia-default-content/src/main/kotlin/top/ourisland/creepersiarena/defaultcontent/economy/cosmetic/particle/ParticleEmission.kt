package top.ourisland.creepersiarena.defaultcontent.economy.cosmetic.particle

import org.bukkit.Color
import org.bukkit.Particle
import top.ourisland.creepersiarena.api.economy.cosmetic.ParticleCosmeticContext

internal data class ParticleEmission(
    val particle: Particle,
    val relativeX: Double,
    val relativeY: Double,
    val relativeZ: Double,
    val offsetX: Double,
    val offsetY: Double,
    val offsetZ: Double,
    val speed: Double,
    val count: Int,
    val force: Boolean,
    val randomColor: Boolean,
    val dustColor: Color,
    val dustScale: Float,
) {

    fun spawn(context: ParticleCosmeticContext) {
        val location = context.origin?.clone()?.add(relativeX, relativeY, relativeZ) ?: return
        val data = data(context)
        context.viewers.forEach {
            if (!it.isOnline) return@forEach
            it.spawnParticle(
                particle,
                location,
                count,
                offsetX,
                offsetY,
                offsetZ,
                speed,
                data,
                force,
            )
        }
    }

    private fun data(context: ParticleCosmeticContext): Any? {
        if (particle == Particle.DUST) {
            return Particle.DustOptions(
                dustColor,
                if (dustScale <= 0.0F) 1.0F else dustScale,
            )
        }

        if (randomColor && particle == Particle.ENTITY_EFFECT) {
            val red = 1 + context.random.nextInt(255)
            val green = 1 + context.random.nextInt(255)
            val blue = 1 + context.random.nextInt(255)
            return Color.fromRGB(red, green, blue)
        }

        return null
    }

    companion object {

        fun particle(raw: String): Particle {
            require(raw.isNotBlank()) { "Particle id must be a non-blank minecraft namespaced id" }
            require(raw.startsWith("minecraft:")) { "Particle id must use the minecraft namespace: $raw" }
            val path = raw.substring("minecraft:".length)
            require(path.matches(Regex("[a-z0-9_]+"))) { "Invalid particle id: $raw" }
            try {
                return Particle.valueOf(path.uppercase())
            } catch (exception: IllegalArgumentException) {
                throw IllegalArgumentException("Unknown particle id: $raw", exception)
            }
        }

    }

}
