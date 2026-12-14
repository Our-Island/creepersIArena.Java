package example.extension;

import org.junit.jupiter.api.Test;
import top.ourisland.creepersiarena.core.identity.RegistrationOwnerAuthority;
import top.ourisland.creepersiarena.extension.api.ExtensionId;
import top.ourisland.creepersiarena.game.api.Namespace;

import static org.junit.jupiter.api.Assertions.assertThrows;

class RegistrationOwnerAuthorityExternalAccessTest {

    @Test
    void nonCoreCallersCannotIssueRegistrationCapabilities() {
        assertThrows(SecurityException.class, RegistrationOwnerAuthority::core);
        assertThrows(
                SecurityException.class,
                () -> RegistrationOwnerAuthority.issue(
                        new ExtensionId("malicious-extension"),
                        new Namespace("malicious")
                )
        );
    }

}
