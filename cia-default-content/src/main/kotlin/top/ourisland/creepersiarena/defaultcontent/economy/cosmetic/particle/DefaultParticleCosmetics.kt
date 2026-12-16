package top.ourisland.creepersiarena.defaultcontent.economy.cosmetic.particle

import net.kyori.adventure.text.Component
import org.bukkit.Color
import org.bukkit.Material
import org.bukkit.configuration.ConfigurationSection
import org.bukkit.configuration.file.YamlConfiguration
import org.bukkit.inventory.ItemStack
import top.ourisland.creepersiarena.api.ability.IAbilityGate
import top.ourisland.creepersiarena.api.config.StrictConfig
import top.ourisland.creepersiarena.api.economy.cosmetic.CosmeticId
import top.ourisland.creepersiarena.api.economy.cosmetic.ICosmeticRegistry
import top.ourisland.creepersiarena.api.economy.cosmetic.ParticleSchedule
import top.ourisland.creepersiarena.defaultcontent.DefaultContentIds
import top.ourisland.creepersiarena.extension.api.ExtensionContext
import top.ourisland.creepersiarena.paper.api.PaperContent
import top.ourisland.creepersiarena.paper.api.ParticleSettings
import kotlin.math.roundToInt

internal object DefaultParticleCosmetics {

    val NONE: CosmeticId = CosmeticId.of(DefaultContentIds.key("none"))

    private const val TRAIL_PATH = "game.cosmetics.particle-trail"
    private const val COSMETICS_PATH = "$TRAIL_PATH.cosmetics.cia"

    fun register(context: ExtensionContext) {
        val paper = context.requireService(PaperContent::class.java)
        val registry = context.requireService(ICosmeticRegistry::class.java)
        val gate = context.requireService(IAbilityGate::class.java)
        val yml = YamlConfiguration.loadConfiguration(
            paper.plugin().dataFolder.toPath().resolve("config.yml").toFile(),
        )
        val trail = StrictConfig.section(
            yml,
            TRAIL_PATH,
            TRAIL_PATH
        )
        val viewerRadius = StrictConfig.decimal(
            trail,
            "viewer-radius",
            15.0,
            "$TRAIL_PATH.viewer-radius",
        )
        requirePositive(viewerRadius, "$TRAIL_PATH.viewer-radius")
        context.service(ParticleSettings::class.java)?.viewerRadius(viewerRadius)
        val cosmeticsRoot = StrictConfig.section(
            trail,
            "cosmetics",
            "$TRAIL_PATH.cosmetics"
        )
        val root = StrictConfig.section(
            cosmeticsRoot,
            "cia",
            COSMETICS_PATH
        ) ?: return
        root.getKeys(false).forEach {
            val path = "$COSMETICS_PATH.$it"
            val section = StrictConfig.section(root, it, path)
                ?: throw IllegalArgumentException("Missing cosmetic section at $path")
            registry.registerCosmetic(paper.owner(), fromSection(it, section, gate, path))
        }
    }

    private fun fromSection(
        key: String,
        section: ConfigurationSection?,
        gate: IAbilityGate,
        path: String,
    ): ConfiguredParticleCosmetic {
        val id = CosmeticId.of(DefaultContentIds.key(key))
        val name = StrictConfig.string(
            section,
            "display-name",
            key,
            "$path.display-name"
        )
        val material = material(
            StrictConfig.string(section, "icon", null, "$path.icon"),
            Material.FIREWORK_STAR,
            "$path.icon",
        )
        val interval = StrictConfig.integer(
            section,
            "interval-ticks",
            20,
            "$path.interval-ticks"
        )
        require(interval > 0) { "Invalid value at $path.interval-ticks: expected > 0" }
        val rawEmissions = StrictConfig.list(
            section,
            "emissions",
            emptyList<Any>(),
            "$path.emissions"
        )
        val emissions = rawEmissions.mapIndexed { index, raw ->
            val entryPath = "$path.emissions[$index]"
            val map = raw as? Map<*, *> ?: throw invalid(entryPath, "mapping", raw)
            emission(map, entryPath)
        }
        return ConfiguredParticleCosmetic(
            id,
            Component.text(name ?: key),
            ItemStack(material),
            ParticleSchedule(interval),
            emissions,
            gate,
        )
    }

    private fun material(
        raw: String?,
        fallback: Material,
        path: String
    ): Material {
        if (raw == null) return fallback
        require(raw.isNotBlank()) {
            "Invalid value at $path: material id cannot be blank"
        }
        val material = Material.matchMaterial(raw, false)
            ?: throw IllegalArgumentException("Invalid value at $path: unknown material id $raw")
        return material
    }

    private fun emission(map: Map<*, *>, path: String): ParticleEmission {
        val particleId = requiredString(
            map,
            "particle", "$path.particle"
        )
        val relative = vector(
            map, "relative-location", "$path.relative-location",
            0.0, 0.0, 0.0,
        )
        val offset = vector(
            map,
            "offset", "$path.offset",
            0.0, 0.0, 0.0
        )
        val dust = vector(
            map,
            "dust-color", "$path.dust-color",
            0.0, 0.0, 0.0
        )
        dust.indices.forEach {
            if (dust[it] in 0.0..1.0) return@forEach
            throw IllegalArgumentException(
                "Invalid value at $path.dust-color[$it]: expected 0.0..1.0",
            )
        }
        val speed = optionalNumber(
            map,
            "speed",
            0.0,
            "$path.speed"
        )
        require(!(speed < 0.0)) { "Invalid value at $path.speed: expected >= 0" }
        val count = optionalInteger(
            map,
            "count",
            1,
            "$path.count"
        )
        require(count > 0) { "Invalid value at $path.count: expected > 0" }
        val dustScale = optionalNumber(
            map,
            "dust-scale",
            1.0,
            "$path.dust-scale"
        ).toFloat()
        require(dustScale > 0.0F) { "Invalid value at $path.dust-scale: expected > 0" }
        return ParticleEmission(
            ParticleEmission.particle(particleId),
            relative[0],
            relative[1],
            relative[2],
            offset[0],
            offset[1],
            offset[2],
            speed,
            count,
            optionalBoolean(
                map,
                "force",
                true,
                "$path.force"
            ),
            optionalBoolean(
                map,
                "random-color",
                false,
                "$path.random-color"
            ),
            Color.fromRGB(
                color(dust[0]),
                color(dust[1]),
                color(dust[2])
            ),
            dustScale,
        )
    }

    private fun vector(
        map: Map<*, *>,
        key: String,
        path: String,
        defaultX: Double,
        defaultY: Double,
        defaultZ: Double,
    ): DoubleArray {
        val raw = map[key] ?: return doubleArrayOf(defaultX, defaultY, defaultZ)
        val list = raw as? List<*> ?: throw invalid(path, "three-number list", raw)
        require(list.size == 3) { "Invalid value at $path: expected exactly 3 numbers" }
        return doubleArrayOf(
            number(list[0], "$path[0]"),
            number(list[1], "$path[1]"),
            number(list[2], "$path[2]"),
        )
    }

    private fun requiredString(
        map: Map<*, *>,
        key: String,
        path: String
    ): String {
        val raw = map[key]
        if (raw !is String || raw.isBlank()) {
            throw invalid(path, "non-blank string", raw)
        }
        return raw
    }

    private fun optionalNumber(
        map: Map<*, *>,
        key: String,
        fallback: Double,
        path: String,
    ): Double =
        map[key]?.let { number(it, path) } ?: fallback

    private fun optionalInteger(
        map: Map<*, *>,
        key: String,
        fallback: Int,
        path: String,
    ): Int =
        when (val raw = map[key]) {
            null -> fallback
            is Byte -> raw.toInt()
            is Short -> raw.toInt()
            is Int -> raw
            is Long if raw in Int.MIN_VALUE..Int.MAX_VALUE -> raw.toInt()
            else -> throw invalid(path, "integer", raw)
        }

    private fun optionalBoolean(
        map: Map<*, *>,
        key: String,
        fallback: Boolean,
        path: String,
    ): Boolean {
        val raw = map[key] ?: return fallback
        return raw as? Boolean ?: throw invalid(path, "boolean", raw)
    }

    private fun number(raw: Any?, path: String): Double {
        if (raw is Number && raw.toDouble().isFinite()) {
            return raw.toDouble()
        }
        throw invalid(path, "finite number", raw)
    }

    private fun color(component: Double): Int =
        (component * 255.0).roundToInt()

    private fun requirePositive(value: Double, path: String) =
        require(value > 0.0) { "Invalid value at $path: expected > 0" }

    private fun invalid(
        path: String,
        expected: String,
        raw: Any?
    ): IllegalArgumentException {
        val actual = if (raw == null) "null" else raw.javaClass.simpleName + " ($raw)"
        return IllegalArgumentException(
            "Invalid value at $path: expected $expected, got $actual",
        )
    }

}
