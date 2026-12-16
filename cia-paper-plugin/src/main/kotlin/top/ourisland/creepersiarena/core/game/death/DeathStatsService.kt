package top.ourisland.creepersiarena.core.game.death

import org.bukkit.entity.Player
import top.ourisland.creepersiarena.api.ability.CoreAbilities
import top.ourisland.creepersiarena.api.ability.IAbilityGate
import top.ourisland.creepersiarena.api.game.death.DeathResult
import top.ourisland.creepersiarena.game.api.GameModeId
import top.ourisland.creepersiarena.game.api.Namespace
import top.ourisland.creepersiarena.game.api.PlayerId
import top.ourisland.creepersiarena.game.api.player.SessionKey
import top.ourisland.creepersiarena.game.runtime.player.PlayerLifecycleManager

class DeathStatsService(
    connections: PlayerLifecycleManager,
    private val abilities: IAbilityGate,
    private val persistentStats: PersistentStatsRepository,
) {

    private val data = connections.scope(Namespace.CORE)
    private val kills = data.key("death/stats/kills", Int::class.javaObjectType)
    private val deaths = data.key("death/stats/deaths", Int::class.javaObjectType)
    private val killScore = data.key("death/stats/kill_score", Int::class.javaObjectType)

    fun record(mode: GameModeId?, result: DeathResult) {
        if (!abilities.isEnabled(CoreAbilities.DEATH_STATS, result.victim, "death_stats"))
            return

        val location = result.victim.location
        persistentStats.record(
            DeathRecord(
                mode,
                result.victim.uniqueId,
                result.killer?.uniqueId,
                result.causeId,
                result.label,
                location.world?.name,
                location.x,
                location.y,
                location.z,
                System.currentTimeMillis(),
            )
        )
        increment(result.victim, deaths)
        if (!result.hasKiller) return
        val killer = result.killer ?: return
        increment(killer, kills)
        increment(killer, killScore)
    }

    @Synchronized
    private fun increment(player: Player, key: SessionKey<Int>) {
        val connection = data.current(PlayerId(player.uniqueId)) ?: return
        key.put(connection, (key[connection] ?: 0) + 1)
    }

}
