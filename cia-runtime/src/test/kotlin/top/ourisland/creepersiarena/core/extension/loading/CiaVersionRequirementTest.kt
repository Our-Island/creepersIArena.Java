package top.ourisland.creepersiarena.core.extension.loading

import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows

class CiaVersionRequirementTest {

    @Test
    fun acceptsExactSnapshotVersionOnly() {
        val requirement = CiaVersionRequirement.parse("0.1.0-SNAPSHOT")

        assertTrue(requirement.accepts("0.1.0-SNAPSHOT"))
        assertFalse(requirement.accepts("0.1.0"))
        assertFalse(requirement.accepts("0.1.1-SNAPSHOT"))
    }

    @Test
    fun evaluatesInclusiveAndExclusiveRangeBounds() {
        val requirement = CiaVersionRequirement.parse("[0.1.0,0.2.0)")

        assertTrue(requirement.accepts("0.1.0"))
        assertTrue(requirement.accepts("0.1.5"))
        assertFalse(requirement.accepts("0.2.0"))
        assertFalse(requirement.accepts("0.0.9"))
    }

    @Test
    fun numericQualifierOrderingDoesNotChangeExactMatching() {
        assertFalse(CiaVersionRequirement.parse("1-01").accepts("1-1"))
        assertTrue(CiaVersionRequirement.parse("[1-01,1-01]").accepts("1-1"))
        assertFalse(CiaVersionRequirement.parse("(1-01,2]").accepts("1-1"))
    }

    @Test
    fun rejectsMalformedExpressions() {
        assertThrows<IllegalArgumentException> { CiaVersionRequirement.parse("") }
        assertThrows<IllegalArgumentException> { CiaVersionRequirement.parse("[0.1.0]") }
        assertThrows<IllegalArgumentException> { CiaVersionRequirement.parse("[0.2.0,0.1.0]") }
    }

}
