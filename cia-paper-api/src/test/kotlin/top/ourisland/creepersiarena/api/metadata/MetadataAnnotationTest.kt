package top.ourisland.creepersiarena.api.metadata

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import top.ourisland.creepersiarena.api.annotation.CiaJobDef
import top.ourisland.creepersiarena.api.annotation.CiaSkillDef
import top.ourisland.creepersiarena.api.skill.SkillType

class MetadataAnnotationTest {

    @Test
    fun readsJobAndSkillAnnotations() {
        val job = JobMetadata.of(TestJob::class.java)
        val skill = SkillMetadata.of(TestSkill::class.java)

        assertEquals("custom:job", job.id.asString())
        assertFalse(job.enabledByDefault)
        assertEquals("custom:job/primary", skill.id.asString())
        assertEquals("custom:job", skill.job.asString())
        assertEquals(SkillType.ACTIVE, skill.type)
        assertEquals(3, skill.slot)
        assertEquals(12, skill.defaultCooldown)
    }

    @Test
    fun missingAnnotationsFailFast() {
        assertThrows<IllegalStateException> { JobMetadata.of(UnannotatedJob::class.java) }
        assertThrows<IllegalStateException> { SkillMetadata.of(UnannotatedSkill::class.java) }
    }

    @CiaJobDef(id = "custom:job", enabledByDefault = false)
    private class TestJob

    private class UnannotatedJob

    @CiaSkillDef(
        id = "custom:job/primary",
        job = "custom:job",
        type = SkillType.ACTIVE,
        slot = 3,
        defaultCooldown = 12
    )
    private class TestSkill

    private class UnannotatedSkill

}
