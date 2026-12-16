package top.ourisland.creepersiarena.core.job.skill.runtime

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test
import top.ourisland.creepersiarena.api.annotation.CiaSkillDef
import top.ourisland.creepersiarena.api.job.JobId
import top.ourisland.creepersiarena.api.skill.*
import top.ourisland.creepersiarena.api.skill.event.ITrigger
import top.ourisland.creepersiarena.core.identity.NamespaceRegistry
import top.ourisland.creepersiarena.core.identity.RegistrationOwnerAuthority
import top.ourisland.creepersiarena.extension.api.ExtensionId
import top.ourisland.creepersiarena.game.api.Namespace

class SkillRegistryTest {

    @Test
    fun groupsSortsAndRejectsDuplicateSkills() {
        val namespaces = NamespaceRegistry()
        val owner = RegistrationOwnerAuthority.issue(
            ExtensionId("extension-a"),
            Namespace("test")
        )
        namespaces.claim(owner)
        val registry = SkillRegistry(
            namespaces,
            {
                when (it.asString()) {
                    "test:job", "test:other" -> owner
                    else -> null
                }
            },
        )
        registry.register(owner, LateSkill())
        registry.register(owner, EarlySkill())
        registry.register(owner, OtherJobSkill())
        assertEquals(
            listOf("test:job/early", "test:job/late"),
            registry.skillsOf(JobId.parse("test:job"))
                    .stream()
                    .map { skill -> skill.id().asString() }
                    .toList(),
        )
        assertEquals(
            owner,
            registry.ownerOf(SkillId.parse("test:job/early")),
        )
        assertEquals(
            listOf("test:other/only"),
            registry.skillsOf(JobId.parse("test:other"))
                    .stream()
                    .map { skill -> skill.id().asString() }
                    .toList(),
        )
        assertThrows(
            RuntimeException::class.java,
            { registry.register(owner, EarlySkill()) },
        )
        assertEquals(3, registry.registeredSkills().size)
    }

    abstract class BaseSkill : ISkillDefinition {

        override fun triggers(): List<ITrigger> =
            listOf()

        override fun icon(): ISkillIcon =
            ISkillIcon { null }

        override fun executor() =
            ISkillExecutor { _, _ -> }
    }

    @CiaSkillDef(
        id = "test:job/late",
        job = "test:job",
        type = SkillType.ACTIVE,
        slot = 8
    )
    class LateSkill : BaseSkill()

    @CiaSkillDef(
        id = "test:job/early",
        job = "test:job",
        type = SkillType.ACTIVE,
        slot = 1
    )
    class EarlySkill : BaseSkill()

    @CiaSkillDef(
        id = "test:other/only",
        job = "test:other",
        type = SkillType.ACTIVE,
        slot = 0
    )
    class OtherJobSkill : BaseSkill()

}
