package top.ourisland.creepersiarena.api.job

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotSame
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows

class JobIdTest {

    @Test
    fun preservesStrictNamespacedIdentity() {
        val id = JobId.parse("cia:creeper")

        assertEquals(JobId.parse("cia:creeper"), id)
        assertNotSame(JobId.parse("cia:creeper"), id)
        assertEquals("cia", id.namespace().value)
        assertEquals("creeper", id.path())
        assertEquals("cia:creeper", id.asString())
        assertEquals("cia:creeper", id.toString())
    }

    @Test
    fun rejectsBlankBareUppercaseAndNormalizedInputs() {
        listOf(
            "",
            "creeper",
            " CIA:Creeper ",
            "cia:creeper.skill"
        ).forEach { raw ->
            assertThrows<IllegalArgumentException> { JobId.parse(raw) }
        }
    }

}
