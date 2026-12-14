package top.ourisland.creepersiarena.core.identity

import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import top.ourisland.creepersiarena.api.identity.RegistrationOwner
import top.ourisland.creepersiarena.extension.api.ExtensionId
import top.ourisland.creepersiarena.game.api.Namespace

class NamespaceRegistryTest {

    @Test
    fun enforcesExclusiveClaimsAndReservedNamespaces() {
        val registry = NamespaceRegistry()
        val first = owner("first-extension", "shared")
        val second = owner("second-extension", "shared")

        registry.claim(first)
        assertEquals(first, registry.owner(Namespace("shared")))
        assertThrows<IllegalStateException> { registry.claim(second) }
        assertThrows<IllegalArgumentException> {
            registry.claim(owner("other-extension", "core"))
        }
        assertThrows<IllegalArgumentException> {
            registry.claim(owner("minecraft-extension", "minecraft"))
        }
    }

    private fun owner(extensionId: String, namespace: String): RegistrationOwner =
        RegistrationOwnerAuthority.issue(
            ExtensionId(extensionId),
            Namespace(namespace)
        )

    @Test
    fun rejectsOwnersThatWereNotIssuedByCoreRuntime() {
        val registry = NamespaceRegistry()
        val fake = object : RegistrationOwner {
            override fun extensionId() =
                ExtensionId("fake-extension")

            override fun namespace() =
                Namespace("fake")
        }

        assertThrows<SecurityException> { registry.claim(fake) }
        assertThrows<SecurityException> { registry.release(fake) }
        assertThrows<SecurityException> {
            registry.requireOwnership(fake, Namespace("fake"))
        }
    }

    @Test
    fun releaseOnlyRemovesTheMatchingOwner() {
        val registry = NamespaceRegistry()
        val owner = owner("sample-extension", "sample")
        registry.claim(owner)

        registry.release(owner("different-extension", "sample"))
        assertEquals(owner, registry.owner(Namespace("sample")))

        registry.release(owner)
        assertNull(registry.owner(Namespace("sample")))
    }

    @Test
    fun textualIdentityCannotForgeAnExistingClaim() {
        val registry = NamespaceRegistry()
        val issued = owner("sample-extension", "sample")
        val forged = owner("sample-extension", "sample")
        registry.claim(issued)

        assertNotSame(issued, forged)
        assertThrows<IllegalStateException> { registry.claim(forged) }
        assertThrows<IllegalArgumentException> {
            registry.requireOwnership(forged, Namespace("sample"))
        }

        registry.release(forged)
        assertSame(issued, registry.owner(Namespace("sample")))
    }

}

class CorePackageCaller {

    fun request() =
        RegistrationOwnerAuthority.core()

}
