package top.ourisland.creepersiarena.core.game.death

import org.bukkit.event.entity.EntityDamageEvent
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import top.ourisland.creepersiarena.api.game.death.DeathAttribution
import top.ourisland.creepersiarena.api.game.death.DeathCauseId
import top.ourisland.creepersiarena.api.game.death.StandardDeathCauses
import top.ourisland.creepersiarena.api.skill.SkillId
import java.util.*

class DamageAttributionStoreTest {

    @Test
    fun keepsRecentAttributionWithinConfiguredWindow() {
        val store = DamageAttributionStore(600L)
        val victimId = UUID.randomUUID()
        val attackerId = UUID.randomUUID()
        val attribution = attribution(victimId, attackerId, 10L)
        store.record(victimId, attribution)
        assertEquals(
            attribution,
            store.findRecent(victimId, 610L),
        )
    }

    private fun attribution(victimId: UUID, attackerId: UUID, tick: Long): DeathAttribution {
        return DeathAttribution(
            causeId = StandardDeathCauses.FALL,
            attackerId = attackerId,
            victimId = victimId,
            selfInflicted = false,
            friendlyFire = false,
            sourceSkillId = null,
            bukkitCause = EntityDamageEvent.DamageCause.FALL,
            tick = tick,
        )
    }

    @Test
    fun expiresAttributionAfterConfiguredWindow() {
        val store = DamageAttributionStore(600L)
        val victimId = UUID.randomUUID()
        store.record(victimId, attribution(victimId, UUID.randomUUID(), 10L))
        assertNull(store.findRecent(victimId, 611L))
    }

    @Test
    fun tickRemovesExpiredAttributions() {
        val store = DamageAttributionStore(600L)
        val victimId = UUID.randomUUID()
        store.record(victimId, attribution(victimId, UUID.randomUUID(), 10L))
        store.tick(611L)
        assertNull(store.findRecent(victimId, 611L))
    }

    @Test
    fun environmentalDamageKeepsRecentEnemyAttackerButReplacesSkillCause() {
        val store = DamageAttributionStore(600L)
        val victimId = UUID.randomUUID()
        val attackerId = UUID.randomUUID()
        store.recordDamage(
            victimId,
            DeathAttribution(
                causeId = DeathCauseId.skill(SkillId.parse("cia:creeper/explosion_enemy")),
                attackerId = attackerId,
                victimId = victimId,
                selfInflicted = false,
                friendlyFire = false,
                sourceSkillId = SkillId.parse("cia:creeper/explode"),
                bukkitCause = EntityDamageEvent.DamageCause.ENTITY_EXPLOSION,
                tick = 10L,
            ),
        )
        val effective = store.recordDamage(
            victimId,
            DeathAttribution(
                causeId = StandardDeathCauses.FALL,
                attackerId = null,
                victimId = victimId,
                selfInflicted = false,
                friendlyFire = false,
                sourceSkillId = null,
                bukkitCause = EntityDamageEvent.DamageCause.FALL,
                tick = 12L,
            ),
        )
        assertEquals(StandardDeathCauses.FALL, effective.causeId)
        assertEquals(attackerId, effective.attackerId)
        assertEquals(
            StandardDeathCauses.FALL,
            store.findRecent(victimId, 12L)?.causeId,
        )
    }

    @Test
    fun environmentalDamageAfterSelfInflictedSkillDoesNotKeepSelfAttribution() {
        val store = DamageAttributionStore(600L)
        val victimId = UUID.randomUUID()
        store.recordDamage(
            victimId,
            DeathAttribution(
                causeId = DeathCauseId.skill(SkillId.parse("cia:creeper/explosion_self")),
                attackerId = victimId,
                victimId = victimId,
                selfInflicted = true,
                friendlyFire = true,
                sourceSkillId = SkillId.parse("cia:creeper/explode"),
                bukkitCause = EntityDamageEvent.DamageCause.ENTITY_EXPLOSION,
                tick = 10L,
            ),
        )
        val effective = store.recordDamage(
            victimId,
            DeathAttribution(
                causeId = StandardDeathCauses.CONTACT,
                attackerId = null,
                victimId = victimId,
                selfInflicted = false,
                friendlyFire = false,
                sourceSkillId = null,
                bukkitCause = EntityDamageEvent.DamageCause.CONTACT,
                tick = 12L,
            ),
        )
        assertEquals(StandardDeathCauses.CONTACT, effective.causeId)
        assertNull(effective.attackerId)
        assertEquals(
            StandardDeathCauses.CONTACT,
            store.findRecent(victimId, 12L)?.causeId,
        )
    }

    @Test
    fun directDamageWithoutAttackerDoesNotCarryRecentSkillAttribution() {
        val store = DamageAttributionStore(600L)
        val victimId = UUID.randomUUID()
        val attackerId = UUID.randomUUID()
        store.recordDamage(
            victimId,
            DeathAttribution(
                causeId = DeathCauseId.skill(SkillId.parse("cia:creeper/explosion_enemy")),
                attackerId = attackerId,
                victimId = victimId,
                selfInflicted = false,
                friendlyFire = false,
                sourceSkillId = SkillId.parse("cia:creeper/explode"),
                bukkitCause = EntityDamageEvent.DamageCause.ENTITY_EXPLOSION,
                tick = 10L,
            ),
        )
        val effective = store.recordDamage(
            victimId,
            DeathAttribution(
                causeId = StandardDeathCauses.DIRECT_HIT,
                attackerId = null,
                victimId = victimId,
                selfInflicted = false,
                friendlyFire = false,
                sourceSkillId = null,
                bukkitCause = EntityDamageEvent.DamageCause.MAGIC,
                tick = 12L,
            ),
        )
        assertEquals(StandardDeathCauses.DIRECT_HIT, effective.causeId)
        assertNull(effective.attackerId)
    }

}
