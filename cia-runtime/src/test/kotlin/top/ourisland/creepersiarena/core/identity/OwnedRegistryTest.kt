package top.ourisland.creepersiarena.core.identity

import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import top.ourisland.creepersiarena.api.identity.RegistrationOwner
import top.ourisland.creepersiarena.api.job.JobId
import top.ourisland.creepersiarena.extension.api.ExtensionId
import top.ourisland.creepersiarena.game.api.Namespace
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger

class OwnedRegistryTest {

    @Test
    fun checksOwnershipAndRejectsDuplicateRegistrations() {
        val namespaces = NamespaceRegistry()
        val owner = owner("sample-extension", "sample")
        val foreign = owner("foreign-extension", "foreign")
        namespaces.claim(owner)
        namespaces.claim(foreign)
        val registry = OwnedRegistry<JobId, String>(namespaces)
        val id = JobId.parse("sample:warrior")

        registry.register(owner, id, "first")

        assertEquals("first", registry[id]?.value)
        assertThrows<DuplicateRegistrationException> { registry.register(owner, id, "second") }
        assertThrows<IllegalArgumentException> {
            registry.register(foreign, JobId.parse("sample:mage"), "invalid")
        }
    }

    private fun owner(extensionId: String, namespace: String): RegistrationOwner =
        RegistrationOwnerAuthority.issue(ExtensionId(extensionId), Namespace(namespace))

    @Test
    fun validatesDuplicateBeforeRunningInitializer() {
        val namespaces = NamespaceRegistry()
        val owner = owner("sample-extension", "sample")
        namespaces.claim(owner)
        val registry = OwnedRegistry<JobId, String>(namespaces)
        val id = JobId.parse("sample:warrior")
        registry.register(owner, id, "existing")

        val initialized = AtomicBoolean(false)
        assertThrows<DuplicateRegistrationException> {
            registry.registerInitialized(owner, id, "replacement") {
                initialized.set(true)
            }
        }

        assertFalse(initialized.get())
        assertEquals("existing", registry[id]?.value)
    }

    @Test
    fun failedInitializerDoesNotCommitRegistration() {
        val namespaces = NamespaceRegistry()
        val owner = owner("sample-extension", "sample")
        namespaces.claim(owner)
        val registry = OwnedRegistry<JobId, String>(namespaces)
        val id = JobId.parse("sample:warrior")

        assertThrows<IllegalStateException> {
            registry.registerInitialized(owner, id, "candidate") {
                throw IllegalStateException("initialization failed")
            }
        }

        assertNull(registry[id])
    }

    @Test
    fun batchValidationRejectsDuplicatesBeforeAnyInitializerRuns() {
        val namespaces = NamespaceRegistry()
        val owner = owner("sample-extension", "sample")
        namespaces.claim(owner)
        val registry = OwnedRegistry<JobId, String>(namespaces)
        val initialized = AtomicInteger()
        val id = JobId.parse("sample:warrior")

        assertThrows<DuplicateRegistrationException> {
            registry.registerAllInitialized(
                owner,
                listOf(
                    OwnedRegistry.Registration(id, "first"),
                    OwnedRegistry.Registration(id, "second")
                )
            ) { initialized.incrementAndGet() }
        }

        assertEquals(0, initialized.get())
        assertNull(registry[id])
    }

    @Test
    fun reentrantRegistrationCannotClaimAnInitializingId() {
        val namespaces = NamespaceRegistry()
        val owner = owner("sample-extension", "sample")
        namespaces.claim(owner)
        val registry = OwnedRegistry<JobId, String>(namespaces)
        val id = JobId.parse("sample:warrior")

        assertThrows<IllegalStateException> {
            registry.registerInitialized(owner, id, "outer") {
                registry.register(owner, id, "reentrant")
            }
        }

        assertNull(registry[id])
    }

    @Test
    fun batchInitializerFailureCommitsNoEntries() {
        val namespaces = NamespaceRegistry()
        val owner = owner("sample-extension", "sample")
        namespaces.claim(owner)
        val registry = OwnedRegistry<JobId, String>(namespaces)
        val first = JobId.parse("sample:first")
        val second = JobId.parse("sample:second")

        assertThrows<IllegalStateException> {
            registry.registerAllInitialized(
                owner,
                listOf(
                    OwnedRegistry.Registration(first, "first"),
                    OwnedRegistry.Registration(second, "second")
                )
            ) { value ->
                check(value != "second") { "initialization failed" }
            }
        }

        assertNull(registry.get(first))
        assertNull(registry.get(second))
    }

    @Test
    fun replaceOwnerIsAtomicAndCannotOverwriteAnotherOwner() {
        val namespaces = NamespaceRegistry()
        val alpha = owner("alpha-extension", "alpha")
        val beta = owner("beta-extension", "beta")
        namespaces.claim(alpha)
        namespaces.claim(beta)
        val registry = OwnedRegistry<JobId, String>(namespaces)
        registry.register(alpha, JobId.parse("alpha:one"), "one")
        registry.register(beta, JobId.parse("beta:kept"), "kept")

        registry.replaceOwner(
            alpha,
            listOf(
                OwnedRegistry.Registration(JobId.parse("alpha:two"), "two"),
                OwnedRegistry.Registration(JobId.parse("alpha:three"), "three")
            )
        )

        assertNull(registry.get(JobId.parse("alpha:one")))
        assertEquals("two", registry[JobId.parse("alpha:two")]?.value)
        assertEquals("kept", registry[JobId.parse("beta:kept")]?.value)

        assertThrows<IllegalArgumentException> {
            registry.replaceOwner(
                alpha, listOf(
                    OwnedRegistry.Registration(JobId.parse("beta:kept"), "overwrite")
                )
            )
        }
        assertEquals("two", registry[JobId.parse("alpha:two")]?.value)
        assertEquals("kept", registry[JobId.parse("beta:kept")]?.value)
    }

}
