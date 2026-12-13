package top.ourisland.creepersiarena.defaultcontent;

import top.ourisland.creepersiarena.api.ICiaExtensionContext;
import top.ourisland.creepersiarena.api.identity.ExtensionSessionData;

import java.util.Objects;
import org.jspecify.annotations.NonNull;

/**
 * Runtime-issued identity scope for bundled content. Installed before annotated content classes are
 * initialized.
 */
public final class DefaultContentRuntimeIdentity {

    private static volatile ExtensionSessionData sessionData;

    private DefaultContentRuntimeIdentity() {
    }

    public static synchronized void install(@NonNull ICiaExtensionContext context) {
        Objects.requireNonNull(context, "context is marked non-null but is null");
        install(context.sessionData());
    }

    static synchronized void install(@NonNull ExtensionSessionData issued) {
        Objects.requireNonNull(issued, "issued is marked non-null but is null");
        if (sessionData != null && sessionData != issued) {
            throw new IllegalStateException("Default-content runtime identity is already installed");
        }
        sessionData = issued;
    }

    public static ExtensionSessionData sessionData() {
        var current = sessionData;
        if (current == null) {
            throw new IllegalStateException(
                    "Default-content runtime identity has not been installed");
        }
        return current;
    }

}
