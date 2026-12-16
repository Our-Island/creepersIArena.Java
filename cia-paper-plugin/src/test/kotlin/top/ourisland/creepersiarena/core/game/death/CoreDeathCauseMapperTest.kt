package top.ourisland.creepersiarena.core.game.death

import org.bukkit.event.entity.EntityDamageEvent
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test
import top.ourisland.creepersiarena.api.game.death.StandardDeathCauses
import top.ourisland.creepersiarena.paper.adapter.CoreDeathCauseMapper

class CoreDeathCauseMapperTest {

    @Test
    fun mapsEnvironmentalDamageToStandardCauses() {
        assertEquals(
            CoreDeathCauseMapper.fromDamageCause(EntityDamageEvent.DamageCause.CONTACT),
            StandardDeathCauses.CONTACT,
        )
        assertEquals(
            CoreDeathCauseMapper.fromDamageCause(EntityDamageEvent.DamageCause.VOID),
            StandardDeathCauses.VOID,
        )
        assertEquals(
            CoreDeathCauseMapper.fromDamageCause(EntityDamageEvent.DamageCause.LAVA),
            StandardDeathCauses.FIRE,
        )
        assertEquals(
            CoreDeathCauseMapper.fromDamageCause(EntityDamageEvent.DamageCause.FALL),
            StandardDeathCauses.FALL,
        )
        assertEquals(
            CoreDeathCauseMapper.fromDamageCause(EntityDamageEvent.DamageCause.DROWNING),
            StandardDeathCauses.DROWNING,
        )
    }

    @Test
    fun mapsCombatDamageToDirectHit() {
        assertEquals(
            CoreDeathCauseMapper.fromDamageCause(EntityDamageEvent.DamageCause.PROJECTILE),
            StandardDeathCauses.DIRECT_HIT,
        )
        assertEquals(
            CoreDeathCauseMapper.fromDamageCause(EntityDamageEvent.DamageCause.ENTITY_ATTACK),
            StandardDeathCauses.DIRECT_HIT,
        )
    }

    @Test
    fun classifiesExplicitEnvironmentalDamage() {
        assertTrue(
            CoreDeathCauseMapper.isExplicitEnvironmentalDamage(EntityDamageEvent.DamageCause.FALL),
        )
        assertTrue(
            CoreDeathCauseMapper.isExplicitEnvironmentalDamage(EntityDamageEvent.DamageCause.VOID),
        )
        assertFalse(
            CoreDeathCauseMapper.isExplicitEnvironmentalDamage(EntityDamageEvent.DamageCause.PROJECTILE),
        )
    }

}
