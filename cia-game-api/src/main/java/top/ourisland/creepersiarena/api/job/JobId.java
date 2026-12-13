package top.ourisland.creepersiarena.api.job;

import top.ourisland.creepersiarena.api.identity.CiaKey;
import top.ourisland.creepersiarena.api.identity.CiaNamespace;
import top.ourisland.creepersiarena.api.identity.CiaResourceId;

import java.util.Objects;
import org.jspecify.annotations.NonNull;

/**
 * Domain-specific globally namespaced resource identifier.
 */
public record JobId(
        @NonNull CiaKey key
) implements CiaResourceId {

    public JobId {
        Objects.requireNonNull(key, "key is marked non-null but is null");
    }

    public static @NonNull JobId parse(String raw) {
        return new JobId(CiaKey.parse(raw));
    }

    public static @NonNull JobId of(CiaKey key) {
        return new JobId(key);
    }

    public static @NonNull JobId of(
            CiaNamespace namespace,
            String path
    ) {
        return new JobId(CiaKey.of(namespace, path));
    }

    @Override
    public @NonNull String toString() {
        return asString();
    }

}
