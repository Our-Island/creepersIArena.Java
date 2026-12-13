package top.ourisland.creepersiarena.core.game.death

import org.bukkit.entity.Player
import top.ourisland.creepersiarena.api.game.death.DeathMessageLabel
import top.ourisland.creepersiarena.game.runtime.player.CombatRules
import java.util.*

class DeathStreakService(validTicks: Long = CombatRules.STREAK_WINDOW) {

    private val lifetime = validTicks.coerceAtLeast(1)
    private val streaks = mutableMapOf<UUID, Streak>()

    private data class Streak(
        val count: Int,
        val expiresAt: Long
    )

    @JvmRecord
    data class StreakOutcome(
        val killerStreakAfterKill: Int,
        val victimStreakBeforeDeath: Int,
        val label: DeathMessageLabel,
    )

    fun apply(victim: Player, killer: Player?, currentTick: Long): StreakOutcome {
        val victimId = victim.uniqueId
        val ended = currentStreak(victimId, currentTick)
        streaks.remove(victimId)
        val killerId = killer?.uniqueId?.takeUnless { it == victimId }
        val count = when (killerId) {
            null -> 0
            else -> currentStreak(killerId, currentTick) + 1
        }
        if (killerId != null)
            streaks[killerId] = Streak(count, currentTick + lifetime)
        return StreakOutcome(
            count,
            ended,
            CombatRules.label(count, ended)
        )
    }

    fun currentStreak(playerId: UUID?, currentTick: Long): Int {
        val streak = streaks[playerId] ?: return 0
        if (currentTick <= streak.expiresAt) return streak.count
        streaks.remove(playerId)
        return 0
    }

    fun clear(playerId: UUID?) {
        streaks.remove(playerId)
    }

    fun clearAll() =
        streaks.clear()

    fun tick(currentTick: Long) {
        streaks.values.removeIf { currentTick > it.expiresAt }
    }

}
