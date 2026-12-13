package top.ourisland.creepersiarena.core.game.death

import top.ourisland.creepersiarena.api.game.death.DeathAttribution
import top.ourisland.creepersiarena.game.runtime.player.CombatRules
import top.ourisland.creepersiarena.paper.adapter.CoreDeathCauseMapper
import java.util.*

class DamageAttributionStore(validTicks: Long = CombatRules.HIT_WINDOW) {

    private val lifetime = validTicks.coerceAtLeast(1)
    private val hits = mutableMapOf<UUID, DeathAttribution>()
    private var tick = 0L

    fun currentTick() = tick

    fun record(victimId: UUID, attribution: DeathAttribution) {
        hits[victimId] = attribution
    }

    fun recordDamage(victimId: UUID, attribution: DeathAttribution): DeathAttribution =
        attribution.withRecentAttacker(victimId).also { record(victimId, it) }

    private fun DeathAttribution.withRecentAttacker(victimId: UUID): DeathAttribution {
        if (attackerId() != null) return this
        if (!CoreDeathCauseMapper.isExplicitEnvironmentalDamage(bukkitCause())) return this
        val recent = recentHit(victimId, tick()) ?: return this
        val attacker = recent.attackerId() ?: return this
        if (recent.selfInflicted() || attacker == victimId) return this
        return DeathAttribution(
            causeId(),
            attacker,
            victimId(),
            false,
            recent.friendlyFire(),
            null,
            bukkitCause(),
            tick(),
        )
    }

    fun findRecent(victimId: UUID?, currentTick: Long): Optional<DeathAttribution> =
        Optional.ofNullable(recentHit(victimId, currentTick))

    private fun recentHit(victimId: UUID?, currentTick: Long): DeathAttribution? {
        val hit = hits[victimId] ?: return null
        if (currentTick - hit.tick() <= lifetime) return hit
        hits.remove(victimId)
        return null
    }

    fun clear(victimId: UUID?) {
        hits.remove(victimId)
    }

    fun clearAll() =
        hits.clear()

    fun tick(currentTick: Long) {
        tick = maxOf(tick, currentTick)
        hits.values.removeIf { tick - it.tick() > lifetime }
    }

}
