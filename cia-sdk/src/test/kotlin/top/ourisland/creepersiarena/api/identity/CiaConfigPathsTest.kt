package top.ourisland.creepersiarena.api.identity

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import top.ourisland.creepersiarena.api.skill.SkillId

class CiaConfigPathsTest {

    @Test
    fun mapsSlashPathsToNestedConfigurationSections() {
        val id = SkillId.parse("cia:creeper/crossbow")
        assertEquals("cia.creeper.crossbow", CiaConfigPaths.section(id))
    }

}
