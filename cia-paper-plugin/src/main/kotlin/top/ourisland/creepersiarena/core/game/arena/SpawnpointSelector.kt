package top.ourisland.creepersiarena.core.game.arena

import org.bukkit.Location
import org.bukkit.entity.Player
import top.ourisland.creepersiarena.api.game.arena.ArenaInstance

class SpawnpointSelector {

    fun pickLeastCrowded(
        spawnpoints: List<Location>?,
        candidates: Collection<Player?>,
        radius: Double,
    ): Location? {
        if (spawnpoints.isNullOrEmpty()) return null
        var best = Integer.MAX_VALUE
        val bestList: MutableList<Location> = ArrayList()
        val r2 = radius * radius
        for (base in spawnpoints) {
            var count = 0
            for (p in candidates) {
                if (p?.isOnline != true) continue
                if (base.world == null) continue
                if (p.world.uid != base.world?.uid) continue
                if (p.location.distanceSquared(base) <= r2) count++
            }
            if (count < best) {
                best = count
                bestList.clear()
                bestList.add(base)
            } else if (count == best) {
                bestList.add(base)
            }
        }
        return bestList.random().clone()
    }

    fun pickRandom(spawnpoints: List<Location>?): Location? =
        when {
            spawnpoints.isNullOrEmpty() -> null
            else -> spawnpoints.random().clone()
        }

    fun pickGroupFirst(arena: ArenaInstance?, group: String?): Location? =
        when {
            arena == null || group == null -> null
            else -> arena.spawnGroup(group).firstOrNull()?.clone()
        }

}
