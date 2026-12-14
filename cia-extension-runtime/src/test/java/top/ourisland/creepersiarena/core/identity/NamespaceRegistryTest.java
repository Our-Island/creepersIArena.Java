package top.ourisland.creepersiarena.core.identity;

import org.jspecify.annotations.NonNull;
import org.junit.jupiter.api.Test;
import top.ourisland.creepersiarena.api.identity.RegistrationOwner;
import top.ourisland.creepersiarena.extension.api.ExtensionId;
import top.ourisland.creepersiarena.game.api.Namespace;

import static org.junit.jupiter.api.Assertions.*;

class NamespaceRegistryTest {

    @Test
    void enforcesExclusiveClaimsAndReservedNamespaces() {
        var registry = new NamespaceRegistry();
        var first = owner("first-extension", "shared");
        var second = owner("second-extension", "shared");

        registry.claim(first);
        assertEquals(first, registry.owner(new Namespace("shared")));
        assertThrows(IllegalStateException.class, () -> registry.claim(second));
        assertThrows(IllegalArgumentException.class,
                () -> registry.claim(owner("other-extension", "core")));
        assertThrows(IllegalArgumentException.class,
                () -> registry.claim(owner("minecraft-extension", "minecraft")));
    }

    private static RegistrationOwner owner(String extensionId, String namespace) {
        return RegistrationOwnerAuthority.issue(new ExtensionId(extensionId), new Namespace(namespace));
    }

    @Test
    void rejectsOwnersThatWereNotIssuedByCoreRuntime() {
        var registry = new NamespaceRegistry();
        var fake = new RegistrationOwner() {
            @Override
            public @NonNull ExtensionId extensionId() {
                return new ExtensionId("fake-extension");
            }

            @Override
            public @NonNull Namespace namespace() {
                return new Namespace("fake");
            }
        };

        assertThrows(SecurityException.class, () -> registry.claim(fake));
        assertThrows(SecurityException.class, () -> registry.release(fake));
        assertThrows(SecurityException.class, () -> registry.requireOwnership(fake, new Namespace("fake")));
    }

    @Test
    void releaseOnlyRemovesTheMatchingOwner() {
        var registry = new NamespaceRegistry();
        var owner = owner("sample-extension", "sample");
        registry.claim(owner);

        registry.release(owner("different-extension", "sample"));
        assertEquals(owner, registry.owner(new Namespace("sample")));

        registry.release(owner);
        assertNull(registry.owner(new Namespace("sample")));
    }

    @Test
    void textualIdentityCannotForgeAnExistingClaim() {
        var registry = new NamespaceRegistry();
        var issued = owner("sample-extension", "sample");
        var forged = owner("sample-extension", "sample");
        registry.claim(issued);

        assertNotSame(issued, forged);
        assertThrows(IllegalStateException.class, () -> registry.claim(forged));
        assertThrows(
                IllegalArgumentException.class,
                () -> registry.requireOwnership(forged, new Namespace("sample"))
        );

        registry.release(forged);
        assertSame(issued, registry.owner(new Namespace("sample")));
    }

}
