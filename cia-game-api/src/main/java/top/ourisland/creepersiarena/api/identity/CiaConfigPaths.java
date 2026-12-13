package top.ourisland.creepersiarena.api.identity;

import java.util.Objects;
import org.jspecify.annotations.NonNull;

/**
 * Canonical mapping between resource ids and nested YAML sections.
 */
public final class CiaConfigPaths {

    private CiaConfigPaths() {
    }

    public static @NonNull String section(@NonNull CiaResourceId id) {
        Objects.requireNonNull(id, "id is marked non-null but is null");
        return "%s.%s".formatted(
                id.namespace().value(),
                id.path().value().replace('/', '.')
        );
    }

}
