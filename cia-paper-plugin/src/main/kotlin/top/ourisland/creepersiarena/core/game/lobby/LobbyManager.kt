package top.ourisland.creepersiarena.core.game.lobby

import org.bukkit.Location
import org.bukkit.World
import org.slf4j.Logger
import top.ourisland.creepersiarena.api.region.Bounds2D
import top.ourisland.creepersiarena.api.region.Region2D
import top.ourisland.creepersiarena.core.config.model.GlobalConfig

class LobbyManager(
    private val world: World,
    private val logger: Logger
) {

    @Volatile
    private var lobbies: Map<String, LobbyInstance> = emptyMap()

    fun checkpoint(): () -> Unit {
        val previous = lobbies
        return { lobbies = previous }
    }

    fun reload(globalConfig: GlobalConfig) {
        logger.info("[Lobby] Starting to (re)load lobbies...")
        val loaded = globalConfig.lobbies.mapValues { (lobbyId, lob) ->
            val anchor = Location(world, lob.x + 0.5, lob.y, lob.z + 0.5)
            val minX = minOf(lob.fromX, lob.toX)
            val maxX = maxOf(lob.fromX, lob.toX)
            val minZ = minOf(lob.fromZ, lob.toZ)
            val maxZ = maxOf(lob.fromZ, lob.toZ)
            val b = Bounds2D.of(minX, minZ, maxX, maxZ)
            val region = Region2D(world, b)
            val entryZone = lob.entry?.takeIf { it.timeMs > 0 }?.let { entry ->
                EntryZone.of(
                    entry.timeMs,
                    entry.fromX,
                    entry.fromY,
                    entry.fromZ,
                    entry.toX,
                    entry.toY,
                    entry.toZ,
                )
            }
            if (entryZone != null) {
                logger.info(
                    "[Lobby] Lobby entry loaded: id={} timeMs={} box=[({}, {}, {}) -> ({}, {}, {})]",
                    lobbyId,
                    entryZone.timeMs,
                    entryZone.minX,
                    entryZone.minY,
                    entryZone.minZ,
                    entryZone.maxX,
                    entryZone.maxY,
                    entryZone.maxZ,
                )
            }
            logger.info(
                "[Lobby] Lobby loaded: id={} anchor=({}, {}, {}) bounds=[({}, {}) -> ({}, {})]",
                lobbyId,
                anchor.x.toInt(),
                anchor.y.toInt(),
                anchor.z.toInt(),
                b.minX,
                b.minZ,
                b.maxX,
                b.maxZ,
            )
            LobbyInstance(lobbyId, anchor, region, entryZone)
        }
        listOf("hub", "death").forEach {
            if (it !in loaded) {
                logger.warn(
                    "[Lobby] Lobby '{}' is not configured in config.yml (lobbies.{}).",
                    it,
                    it
                )
            }
        }
        lobbies = loaded
        logger.info("[Lobby] Finished (re)loading lobbies. (lobbies={})", loaded.size)
    }

    fun anchorOrSpawn(id: String): Location =
        lobbies[id]?.anchor?.clone() ?: world.spawnLocation

    fun region(id: String) =
        lobbies[id]?.region

    fun entryZone(id: String) =
        lobbies[id]?.entryZone

}

data class LobbyInstance(
    val id: String,
    val anchor: Location,
    val region: Region2D,
    val entryZone: EntryZone?,
)
