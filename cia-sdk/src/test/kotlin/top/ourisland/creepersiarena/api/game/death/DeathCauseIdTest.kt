package top.ourisland.creepersiarena.api.game.death

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import top.ourisland.creepersiarena.api.skill.SkillId
import top.ourisland.creepersiarena.game.api.Namespace

class DeathCauseIdTest {

    @Test
    fun standardFactoriesUseCoreNamespace() {
        assertEquals("core:accident/fall", DeathCauseId.accident("fall").asString())
        assertEquals("core:combat/direct_hit", DeathCauseId.combat("direct_hit").asString())
    }

    @Test
    fun skillFactoryKeepsSkillNamespaceAndPath() {
        assertEquals(
            "cia:skill/creeper/explosion_enemy",
            DeathCauseId.skill(SkillId.parse("cia:creeper/explosion_enemy")).asString()
        )
        assertEquals(
            "my-addon:skill/assassin/backstab",
            DeathCauseId.skill(SkillId.parse("my-addon:assassin/backstab")).asString()
        )
    }

    @Test
    fun customFactoryKeepsExplicitNamespace() {
        assertEquals(
            "my-addon:special/cause",
            DeathCauseId.custom(Namespace("my-addon"), "special/cause").asString()
        )
    }

    @Test
    fun invalidInputFailsFast() {
        listOf("cia:", "generic").forEach { raw ->
            assertThrows<IllegalArgumentException> { DeathCauseId.parse(raw) }
        }
    }

}
