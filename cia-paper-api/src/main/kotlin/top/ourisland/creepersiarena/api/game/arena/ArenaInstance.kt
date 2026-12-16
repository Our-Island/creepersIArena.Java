package top.ourisland.creepersiarena.api.game.arena

import org.bukkit.Location
import org.bukkit.World
import top.ourisland.creepersiarena.api.config.IArenaConfigView
import top.ourisland.creepersiarena.api.region.Region2D
import top.ourisland.creepersiarena.game.api.ArenaId
import top.ourisland.creepersiarena.game.api.GameModeId

@ConsistentCopyVisibility
data class ArenaInstance private constructor(
    val id: ArenaId,
    val nameKey: String,
    val type: GameModeId,
    private val center: Location,
    val region: Region2D,
    private val spawns: List<Location>,
    private val teamSpawns: Map<String, Location>,
    private val groups: Map<String, List<Location>>,
    val config: IArenaConfigView
) {

    val anchor: Location get() = center.clone()
    val world: World? get() = center.world
    val spawnpoints: List<Location> get() = spawns.cloned()
    val teamSpawnpoints: Map<String, Location> get() = teamSpawns.copyValues { it.clone() }
    val spawnGroups: Map<String, List<Location>> get() = groups.copyValues { it.cloned() }

    fun matches(type: GameModeId?): Boolean =
        this.type == type

    fun firstSpawnOrAnchor(group: String?): Location =
        spawnGroup(group).firstOrNull() ?: anchor

    fun spawnGroup(group: String?): List<Location> =
        groups[group?.trim()?.lowercase()]?.cloned().orEmpty()

    companion object {

        @JvmStatic
        @JvmName("create")
        operator fun invoke(
            id: ArenaId,
            nameKey: String,
            type: GameModeId,
            anchor: Location,
            region: Region2D,
            spawnpoints: List<Location>,
            teamSpawnpoints: Map<String, Location>,
            spawnGroups: Map<String, List<Location>>,
            config: IArenaConfigView
        ): ArenaInstance =
            ArenaInstance(
                id,
                nameKey,
                type,
                anchor.clone(),
                region,
                spawnpoints.cloned(),
                teamSpawnpoints.normalized("team spawn") { it.clone() },
                spawnGroups.normalized("spawn") { it.cloned() },
                config
            )

    }

}

private inline fun <T> Map<String, T>.copyValues(copy: (T) -> T): Map<String, T> =
    buildMap {
        for ((key, value) in this@copyValues) put(key, copy(value))
    }

private val validGroup = Regex("[a-z0-9][a-z0-9_-]*")

private fun List<Location>.cloned(): List<Location> =
    buildList(size) {
        for (location in this@cloned) add(location.clone())
    }

private inline fun <T> Map<String, T>.normalized(kind: String, copy: (T) -> T): Map<String, T> =
    buildMap {
        for ((raw, value) in this@normalized) {
            val group = raw.trim().lowercase()
            require(group.isNotEmpty()) { "Spawn group must not be null or blank" }
            require(validGroup.matches(group)) { "Invalid spawn group: $raw" }
            require(
                put(
                    group,
                    copy(value)
                ) == null
            ) { "Duplicate $kind group after normalization: $group" }
        }
    }
