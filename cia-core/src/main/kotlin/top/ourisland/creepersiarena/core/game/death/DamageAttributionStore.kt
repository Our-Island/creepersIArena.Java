package top.ourisland.creepersiarena.core.game.death

import top.ourisland.creepersiarena.api.game.death.DeathAttribution
import top.ourisland.creepersiarena.game.api.Participation
import top.ourisland.creepersiarena.game.runtime.player.CombatRules
import top.ourisland.creepersiarena.paper.adapter.CoreDeathCauseMapper
import java.util.*

class DamageAttributionStore(validTicks: Long = CombatRules.HIT_WINDOW) {

    private val lifetime = validTicks.coerceAtLeast(1)
    private val hits = mutableMapOf<UUID, DeathAttribution>()
    private val participants = mutableMapOf<UUID, Participation>()
    private var tick = 0L

    @Synchronized
    fun recordDamage(token: Participation, attribution: DeathAttribution) {
        val id = token.player.value
        if (participants.put(id, token) != token) hits.remove(id)
        recordDamage(id, attribution)
    }

    @Synchronized
    fun take(token: Participation): DeathAttribution? {
        val id = token.player.value
        if (!participants.remove(id, token)) return null
        return hits.remove(id)?.takeIf { tick - it.tick() <= lifetime }
    }

    @Synchronized
    fun currentTick() =
        tick

    @Synchronized
    fun record(victimId: UUID, attribution: DeathAttribution) {
        hits[victimId] = attribution
    }

    @Synchronized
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

    @Synchronized
    fun findRecent(victimId: UUID?, currentTick: Long): Optional<DeathAttribution> =
        Optional.ofNullable(recentHit(victimId, currentTick))

    private fun recentHit(victimId: UUID?, currentTick: Long): DeathAttribution? {
        val hit = hits[victimId] ?: return null
        if (currentTick - hit.tick() <= lifetime) return hit
        hits.remove(victimId)
        return null
    }

    @Synchronized
    fun clear(victimId: UUID?) {
        participants.remove(victimId)
        hits.remove(victimId)
    }

    @Synchronized
    fun clearAll() {
        participants.clear()
        hits.clear()
    }

    @Synchronized
    fun tick(currentTick: Long) {
        tick = maxOf(tick, currentTick)
        hits.values.removeIf { tick - it.tick() > lifetime }
        participants.keys.retainAll(hits.keys)
    }

}
