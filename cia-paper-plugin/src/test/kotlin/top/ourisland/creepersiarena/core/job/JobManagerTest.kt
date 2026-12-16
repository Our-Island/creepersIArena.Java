package top.ourisland.creepersiarena.core.job

import org.bukkit.inventory.ItemStack
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test
import top.ourisland.creepersiarena.api.annotation.CiaJobDef
import top.ourisland.creepersiarena.api.game.team.TeamId
import top.ourisland.creepersiarena.api.job.IJob
import top.ourisland.creepersiarena.api.job.JobId
import top.ourisland.creepersiarena.core.identity.NamespaceRegistry
import top.ourisland.creepersiarena.core.identity.RegistrationOwnerAuthority
import top.ourisland.creepersiarena.extension.api.ExtensionId
import top.ourisland.creepersiarena.game.api.Namespace

class JobManagerTest {

    @Test
    fun resolvesOnlyStrictTypedJobIdsAndKeepsOwner() {
        val namespaces = NamespaceRegistry()
        val owner = RegistrationOwnerAuthority.issue(
            ExtensionId("default-content"),
            Namespace("cia")
        )
        namespaces.claim(owner)
        val manager = JobManager(namespaces)
        val job = CreeperLikeJob()
        manager.register(owner, job)
        val id = JobId.parse("cia:creeper")
        assertSame(job, manager.getJob(id))
        assertEquals(owner, manager.ownerOf(id))
        assertEquals(listOf(id), manager.allJobIds)
        assertThrows(
            IllegalArgumentException::class.java,
            { JobId.parse("creeper") },
        )
    }

    @Test
    fun duplicateRegistrationFailsInsteadOfReplacing() {
        val namespaces = NamespaceRegistry()
        val owner = RegistrationOwnerAuthority.issue(
            ExtensionId("default-content"),
            Namespace("cia")
        )
        namespaces.claim(owner)
        val manager = JobManager(namespaces)
        manager.register(owner, CreeperLikeJob())
        assertThrows(
            RuntimeException::class.java,
            { manager.register(owner, CreeperLikeJob()) },
        )
    }

    @CiaJobDef(id = "cia:creeper")
    class CreeperLikeJob : IJob {

        override fun display(): ItemStack =
            error("Unused display")

        override fun armorTemplate(team: TeamId?): Array<ItemStack?> =
            arrayOfNulls(4)

    }

}
