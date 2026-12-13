package top.ourisland.creepersiarena.api.extension;

import top.ourisland.creepersiarena.api.identity.ExtensionId;

import java.util.Objects;
import org.jspecify.annotations.NonNull;

/**
 * Dependency declaration from {@code cia-extension.yml}.
 */
public record CiaExtensionDependency(
        @NonNull ExtensionId id,
        boolean optional
) {

    public CiaExtensionDependency {
        Objects.requireNonNull(id, "id is marked non-null but is null");
    }

    public static @NonNull CiaExtensionDependency required(ExtensionId id) {
        return new CiaExtensionDependency(id, false);
    }

    public static @NonNull CiaExtensionDependency optional(ExtensionId id) {
        return new CiaExtensionDependency(id, true);
    }

}
