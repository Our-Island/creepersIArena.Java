package top.ourisland.creepersiarena.core.extension.discovery

import org.bukkit.inventory.ItemStack
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test
import top.ourisland.creepersiarena.api.annotation.CiaJobDef
import top.ourisland.creepersiarena.api.annotation.CiaSkillDef
import top.ourisland.creepersiarena.api.game.team.TeamId
import top.ourisland.creepersiarena.api.job.IJob
import top.ourisland.creepersiarena.api.job.JobId
import top.ourisland.creepersiarena.api.skill.*
import top.ourisland.creepersiarena.api.skill.event.ITrigger
import top.ourisland.creepersiarena.core.identity.NamespaceRegistry
import top.ourisland.creepersiarena.core.identity.RegistrationOwnerAuthority
import top.ourisland.creepersiarena.extension.api.ExtensionId
import top.ourisland.creepersiarena.game.api.Namespace

class ComponentCatalogTest {

    @Test
    fun tracksOwnersForRegisteredJobsAndSkills() {
        val namespaces = NamespaceRegistry()
        val owner = RegistrationOwnerAuthority.issue(ExtensionId("ext-one"), Namespace("test"))
        namespaces.claim(owner)
        val catalog = ComponentCatalog(namespaces)
        val job = TestJob()
        val skill = TestSkill()
        catalog.registerJob(owner, job)
        catalog.registerSkill(owner, skill)
        assertEquals(listOf(job), catalog.jobs())
        assertEquals(listOf(skill), catalog.skills())
        assertEquals(owner, catalog.ownerOfJob(JobId.parse("test:job")))
        assertEquals(
            owner,
            catalog.ownerOfSkill(SkillId.parse("test:job/primary")),
        )
    }

    @Test
    fun validatesSkillNamespacePathAndJobOwnershipAtRuntime() {
        val namespaces = NamespaceRegistry()
        val alpha = RegistrationOwnerAuthority.issue(
            ExtensionId("alpha-extension"),
            Namespace("alpha")
        )
        val beta = RegistrationOwnerAuthority.issue(
            ExtensionId("beta-extension"),
            Namespace("beta")
        )
        namespaces.claim(alpha)
        namespaces.claim(beta)
        val catalog = ComponentCatalog(namespaces)
        catalog.registerJob(alpha, manualJob("alpha:job"))
        catalog.registerJob(beta, manualJob("beta:job"))
        assertThrows(
            IllegalArgumentException::class.java,
            {
                catalog.registerSkill(
                    alpha,
                    ManualSkill("alpha:job/foreign", "beta:job")
                )
            },
        )
        assertThrows(
            IllegalArgumentException::class.java,
            {
                catalog.registerSkill(
                    alpha,
                    ManualSkill("alpha:unrelated/skill", "alpha:job"),
                )
            },
        )
    }

    private fun manualJob(id: String) =
        object : TestJob() {
            override fun id() =
                JobId.parse(id)
        }

    @CiaJobDef(id = "test:job")
    private open class TestJob : IJob {

        override fun display(): ItemStack =
            error("Unused display")

        override fun armorTemplate(team: TeamId?): Array<ItemStack?> =
            arrayOfNulls(4)

    }

    @CiaSkillDef(
        id = "test:job/primary",
        job = "test:job",
        type = SkillType.ACTIVE,
        slot = 0
    )
    private open class TestSkill : ISkillDefinition {

        override fun triggers() =
            emptyList<ITrigger>()

        override fun icon() =
            ISkillIcon { null }

        override fun executor() =
            ISkillExecutor { _, _ -> }

    }

    private class ManualSkill(id: String, job: String) : TestSkill() {

        private val key = SkillId.parse(id)
        private val parent = JobId.parse(job)

        override fun id() =
            key

        override fun jobId() =
            parent

    }

}
