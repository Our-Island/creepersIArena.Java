package top.ourisland.creepersiarena.core.game.arena

import org.bukkit.Bukkit
import org.bukkit.Location
import org.bukkit.World
import org.slf4j.Logger
import top.ourisland.creepersiarena.api.game.arena.ArenaInstance
import top.ourisland.creepersiarena.api.region.Bounds2D
import top.ourisland.creepersiarena.api.region.Region2D
import top.ourisland.creepersiarena.core.config.model.ArenaConfig
import top.ourisland.creepersiarena.game.api.ArenaId
import top.ourisland.creepersiarena.game.api.GameModeId

class ArenaManager(
    private val world: World,
    private val logger: Logger
) {

    @Volatile
    private var arenas: Map<ArenaId, ArenaInstance> = emptyMap()

    private val spawnpointSelector = SpawnpointSelector()

    fun checkpoint(): () -> Unit {
        val previous = arenas
        return { arenas = previous }
    }

    fun reload(arenaConfig: ArenaConfig) {
        logger.info("[Arena] Starting to (re)load arenas...")
        val loaded = buildMap {
            arenaConfig.arenas.values.forEach {
                val arena = toInstance(it)
                require(put(arena.id, arena) == null) { "Duplicate arena id: ${arena.id}" }
                val anchor = arena.anchor
                logger.info(
                    "[Arena] Arena loaded: id={} type={} nameKey={} anchor=({}, {}, {}) spawnGroups={}",
                    arena.id,
                    arena.type,
                    arena.nameKey,
                    anchor.x.toInt(),
                    anchor.y.toInt(),
                    anchor.z.toInt(),
                    arena.spawnGroups.keys,
                )
            }
        }
        arenas = loaded
        val counts = loaded.values.groupingBy { it.type }.eachCount()
        logger.info(
            "[Arena] Finished (re)loading arenas (arenas={} byType={})",
            loaded.size,
            counts,
        )
    }

    private fun toInstance(def: ArenaConfig.ArenaDef): ArenaInstance {
        val type = def.type
        val anchor = toLocation(def.location)
        val b = Bounds2D.of(
            def.range.minX.toDouble(),
            def.range.minZ.toDouble(),
            def.range.maxX.toDouble(),
            def.range.maxZ.toDouble(),
        )
        val region = Region2D(world, b)
        val spawnGroups = def.spawnGroups
                .mapValues { (_, points) -> points.map(::toLocation) }
        val spList = spawnGroups["default"].orEmpty()
        val teamSp = spawnGroups
                .filter { (key, points) -> key != "default" && points.isNotEmpty() }
                .mapValues { it.value.first() }
        return ArenaInstance(
            def.id,
            def.nameKey,
            type,
            anchor,
            region,
            spList,
            teamSp,
            spawnGroups,
            def::settings,
        )
    }

    private fun toLocation(v: ArenaConfig.Vec3): Location =
        Location(
            world,
            v.x + 0.5,
            v.y.toDouble(),
            v.z + 0.5
        )

    operator fun get(id: ArenaId) =
        arenas[id]

    val all: Collection<ArenaInstance>
        get() = arenas.values

    fun anySpawnForModeOrFallback(type: GameModeId, fallback: Location): Location =
        arenasOf(type).randomOrNull()?.let(::gameSpawn) ?: fallback.clone()

    fun arenasOf(type: GameModeId): List<ArenaInstance> =
        arenas.values.filter { it.type == type }

    fun gameSpawn(arena: ArenaInstance): Location {
        val spawns = arena.spawnGroup("default")
        if (spawns.isEmpty()) {
            return arena.anchor.clone()
        }
        val picked = spawnpointSelector.pickLeastCrowded(
            spawns,
            Bukkit.getOnlinePlayers(),
            10.0
        )
        return picked ?: arena.anchor.clone()
    }

}
