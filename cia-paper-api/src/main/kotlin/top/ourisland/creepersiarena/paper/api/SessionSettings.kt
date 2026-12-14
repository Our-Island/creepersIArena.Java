package top.ourisland.creepersiarena.paper.api

import org.bukkit.Location
import top.ourisland.creepersiarena.api.config.IGameConfigView
import top.ourisland.creepersiarena.api.game.arena.ArenaInstance
import top.ourisland.creepersiarena.game.api.Creation
import top.ourisland.creepersiarena.game.api.player.PlayerSettings
import top.ourisland.creepersiarena.game.api.player.Point
import java.util.*

fun interface SessionSettings {

    /** Read during mode creation. Keep only detached values in the session rules. */
    fun resolve(creation: Creation): ModeSettings

}

class ModeSettings(
    val config: IGameConfigView,
    val arena: ArenaInstance,
    val players: PlayerSettings,
) {

    val spawns: Map<String, List<Point>> = Collections.unmodifiableMap(
        arena.spawnGroups.mapValues { (_, locations) ->
            java.util.List.copyOf(locations.map(Location::point))
        }
    )

}

fun Location.point() =
    Point(
        requireNotNull(world).uid,
        x, y, z,
        yaw, pitch
    )
