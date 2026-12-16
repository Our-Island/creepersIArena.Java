package top.ourisland.creepersiarena.defaultcontent.game.mode.steal.config

import net.kyori.adventure.text.Component
import net.kyori.adventure.text.format.NamedTextColor
import org.bukkit.Location
import org.bukkit.World
import org.bukkit.block.Block
import org.bukkit.configuration.ConfigurationSection
import org.jetbrains.annotations.Unmodifiable
import top.ourisland.creepersiarena.api.config.IArenaConfigView
import top.ourisland.creepersiarena.api.config.StrictConfig
import top.ourisland.creepersiarena.api.game.arena.ArenaInstance

internal class StealArenaConfig(
    redstoneBlocks: List<BlockCuboid>,
    selectionBarriers: List<BlockCuboid>,
    tourPoints: List<TourPoint>,
    val spectatorFallback: Location?,
) {

    val redstoneBlocks: @Unmodifiable List<BlockCuboid> =
        java.util.List.copyOf(redstoneBlocks)
    val selectionBarriers: @Unmodifiable List<BlockCuboid> =
        java.util.List.copyOf(selectionBarriers)
    val tourPoints: @Unmodifiable List<TourPoint> =
        java.util.List.copyOf(tourPoints)

    fun spectatorFallbackOrAnchor(arena: ArenaInstance?): Location? =
        spectatorFallback?.clone()
            ?: arena?.anchor?.add(0.0, 8.0, 0.0)

    val redstoneTargetCount
        get() = redstoneBlocks.sumOf(BlockCuboid::blockCount)

    fun isRedstoneTarget(block: Block?) =
        redstoneBlocks.any { block in it }

    data class BlockCuboid(
        val from: Location,
        val to: Location
    ) {

        val xs get() = bounds(from.blockX, to.blockX)
        val ys get() = bounds(from.blockY, to.blockY)
        val zs get() = bounds(from.blockZ, to.blockZ)

        operator fun contains(block: Block?) =
            block != null
                    && block.world === from.world
                    && block.x in xs
                    && block.y in ys
                    && block.z in zs

        val blockCount
            get() = xs.width * ys.width * zs.width

        private fun bounds(a: Int, b: Int) =
            minOf(a, b)..maxOf(a, b)

        private val IntRange.width
            get() = last - first + 1

    }

    data class TourPoint(
        val location: Location,
        val message: Component
    )

    companion object {

        private const val ROOT_PATH = "arena.settings"

        fun from(arena: ArenaInstance?): StealArenaConfig =
            when (arena) {
                null -> from(IArenaConfigView.EMPTY)
                else -> parse(arena, arena.config, arena.world)
            }

        fun from(config: IArenaConfigView?): StealArenaConfig =
            parse(
                null,
                config ?: IArenaConfigView.EMPTY,
                null,
            )

        private fun parse(
            arena: ArenaInstance?,
            config: IArenaConfigView,
            world: World?,
        ): StealArenaConfig {
            val section = config.section()

            fun cuboids(key: String): List<BlockCuboid> {
                val path = "$ROOT_PATH.$key"
                val entries = StrictConfig.list(
                    section,
                    key,
                    emptyList<Any>(),
                    path
                )
                return entries.mapIndexed { index, entry ->
                    val entryPath = "$path[$index]"
                    val map = entry as? Map<*, *> ?: throw invalid(
                        entryPath,
                        "mapping with from and to",
                        entry
                    )
                    val from = map["from"] ?: throw invalid(
                        "$entryPath.from",
                        "three-number location list",
                        null
                    )
                    val to = map["to"] ?: throw invalid(
                        "$entryPath.to",
                        "three-number location list",
                        null
                    )
                    BlockCuboid(
                        parseLocation(world, from, "$entryPath.from", false),
                        parseLocation(world, to, "$entryPath.to", false)
                    )
                }
            }

            return StealArenaConfig(
                cuboids("redstone-blocks"),
                cuboids("selection-barriers"),
                parseTourPoints(arena, world, section),
                section?.get("spectator-fallback")?.let {
                    parseLocation(
                        world,
                        it,
                        "$ROOT_PATH.spectator-fallback",
                        true
                    )
                } ?: arena?.anchor?.add(0.0, 8.0, 0.0)
            )
        }

        private fun parseTourPoints(
            arena: ArenaInstance?,
            world: World?,
            root: ConfigurationSection?,
        ): List<TourPoint> {
            val section = StrictConfig.section(
                root,
                "tour",
                "$ROOT_PATH.tour"
            )
            val entries = StrictConfig.list(
                section,
                "points",
                emptyList<Any>(),
                "$ROOT_PATH.tour.points"
            )
            if (entries.isEmpty())
                return arena?.let(::defaultTour).orEmpty()

            return entries.mapIndexed { index, entry ->
                val path = "$ROOT_PATH.tour.points[$index]"
                val map = entry as? Map<*, *>
                    ?: throw invalid(
                        path,
                        "mapping",
                        entry
                    )
                val location = map["location"]
                    ?: throw invalid(
                        "$path.location",
                        "location list",
                        null
                    )
                val message = optionalString(
                    map,
                    "message",
                    "观察地图",
                    "$path.message"
                )
                TourPoint(
                    parseLocation(world, location, "$path.location", true),
                    Component.text(message, NamedTextColor.GRAY)
                )
            }
        }

        private fun defaultTour(arena: ArenaInstance) =
            listOf(
                TourPoint(
                    arena.anchor.add(0.0, 10.0, 0.0),
                    Component.text("此处是地图中心，共10块红石矿石", NamedTextColor.GRAY)
                ),
                TourPoint(
                    arena.firstSpawnOrAnchor("red").add(0.0, 6.0, 0.0),
                    Component.text("此处是地图边路之一，共4块红石矿石", NamedTextColor.GRAY)
                ),
                TourPoint(
                    arena.firstSpawnOrAnchor("blue").add(0.0, 6.0, 0.0),
                    Component.text("此处是另一地图边路，共4块红石矿石", NamedTextColor.GRAY)
                )
            )

        private fun parseLocation(
            world: World?,
            raw: Any?,
            path: String,
            allowRotation: Boolean,
        ): Location {
            val values = raw as? List<*> ?: throw invalid(path, "location list", raw)
            val expected = if (allowRotation && values.size == 5) 5 else 3
            if (values.size != expected) {
                val description =
                    if (allowRotation) "exactly 3 or 5 numbers" else "exactly 3 numbers"
                throw IllegalArgumentException(
                    "Invalid value at $path: expected $description",
                )
            }
            val x = number(values[0], "$path[0]")
            val y = number(values[1], "$path[1]")
            val z = number(values[2], "$path[2]")
            val yaw =
                if (expected == 5)
                    number(values[3], "$path[3]").toFloat()
                else
                    0.0F
            val pitch =
                if (expected == 5)
                    number(values[4], "$path[4]").toFloat()
                else
                    0.0F
            return Location(world, x, y, z, yaw, pitch)
        }

        private fun number(raw: Any?, path: String): Double =
            when (raw) {
                is Number if raw.toDouble().isFinite() -> raw.toDouble()
                else -> throw invalid(path, "finite number", raw)
            }

        private fun optionalString(
            map: Map<*, *>,
            key: String,
            fallback: String,
            path: String,
        ): String {
            val raw = map[key] ?: return fallback
            if (raw is String) return raw
            throw invalid(path, "string", raw)
        }

        private fun invalid(path: String, expected: String, raw: Any?): IllegalArgumentException {
            val actual = when (raw) {
                null -> "null"
                else -> "${raw.javaClass.simpleName} ($raw)"
            }
            return IllegalArgumentException(
                "Invalid value at $path: expected $expected, got $actual",
            )
        }

    }

}
