package top.ourisland.creepersiarena.defaultcontent.economy.cosmetic.particle

import org.bukkit.Bukkit
import org.bukkit.configuration.file.YamlConfiguration
import top.ourisland.creepersiarena.api.ability.IAbilityGate
import top.ourisland.creepersiarena.api.config.StrictConfig
import top.ourisland.creepersiarena.api.economy.cosmetic.CosmeticId
import top.ourisland.creepersiarena.api.economy.cosmetic.ICosmeticRegistry
import top.ourisland.creepersiarena.api.economy.cosmetic.IParticleCosmetic
import top.ourisland.creepersiarena.api.economy.cosmetic.ParticleCosmeticContext
import top.ourisland.creepersiarena.defaultcontent.DefaultContentAbilities
import top.ourisland.creepersiarena.defaultcontent.DefaultContentIds
import top.ourisland.creepersiarena.defaultcontent.economy.ParticleLocation
import top.ourisland.creepersiarena.defaultcontent.economy.particleLocation
import top.ourisland.creepersiarena.paper.api.PaperTasks
import top.ourisland.creepersiarena.paper.api.Task
import java.nio.file.Path
import java.util.*

internal class ParticlePreviewDisplayService(
    private val tasks: PaperTasks,
    private val abilities: IAbilityGate,
    private val cosmetics: ICosmeticRegistry,
    configPath: Path,
) : AutoCloseable {

    private val displays = load(configPath)

    private val random = Random()

    private var task: Task? = null

    private var currentTick = 0L

    private fun load(configPath: Path): List<Display> {
        val yml = YamlConfiguration.loadConfiguration(configPath.toFile())
        val root = StrictConfig.section(
            yml,
            DISPLAYS_PATH,
            DISPLAYS_PATH
        ) ?: return emptyList()

        return root.getKeys(false).map { key ->
            val path = "$DISPLAYS_PATH.$key"
            val section = StrictConfig.section(root, key, path)
                ?: throw IllegalArgumentException("Missing display section at $path")
            val cosmetic = StrictConfig.string(section, "cosmetic", null, "$path.cosmetic")
            val location = section.particleLocation(path, defaultY = 100)
            val intervalTicks =
                StrictConfig.integer(section, "interval-ticks", 20, "$path.interval-ticks")
            require(intervalTicks > 0) { "Invalid value at $path.interval-ticks: expected > 0" }
            val viewerRadius =
                StrictConfig.decimal(section, "viewer-radius", 15.0, "$path.viewer-radius")
            require(viewerRadius > 0.0) {
                "Invalid value at $path.viewer-radius: expected > 0"
            }
            Display(
                cosmetic?.let { CosmeticId.parse(it) } ?: CosmeticId.of(DefaultContentIds.key(key)),
                location,
                intervalTicks,
                viewerRadius,
            )
        }
    }

    fun start() {
        close()
        task = tasks.repeatTicks(1L, 1L) { tick() }
    }

    override fun close() {
        val active = task ?: return
        task = null
        active.close()
    }

    private fun tick() {
        currentTick++
        if (!abilities.isEnabledForGame(
                DefaultContentAbilities.PARTICLE_PREVIEW_DISPLAYS,
                "particle_preview",
            )
        ) {
            return
        }
        for ((cosmeticId, point, intervalTicks, viewerRadius) in displays) {
            val particle = cosmetics.cosmetic(cosmeticId) as? IParticleCosmetic ?: continue
            if (currentTick % intervalTicks != 0L) {
                continue
            }
            val origin = point.resolve() ?: continue
            val viewers = Bukkit.getOnlinePlayers().filter {
                it.world == origin.world && it.location.distanceSquared(origin) <= viewerRadius * viewerRadius
            }
            particle.spawn(
                ParticleCosmeticContext(
                    null,
                    origin,
                    viewers,
                    random,
                    currentTick
                ),
            )
        }
    }

    private data class Display(
        val cosmeticId: CosmeticId,
        val point: ParticleLocation,
        val intervalTicks: Int,
        val viewerRadius: Double,
    )

    companion object {

        private const val DISPLAYS_PATH =
            "game.abilities.cia.particle_preview_displays.settings.displays"

    }

}
