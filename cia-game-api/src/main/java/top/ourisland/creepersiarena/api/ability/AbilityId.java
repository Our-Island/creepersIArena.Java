package top.ourisland.creepersiarena.api.ability;

import top.ourisland.creepersiarena.api.identity.CiaKey;
import top.ourisland.creepersiarena.api.identity.CiaNamespace;
import top.ourisland.creepersiarena.api.identity.CiaResourceId;

import java.util.Objects;
import org.jspecify.annotations.NonNull;

/**
 * Domain-specific globally namespaced resource identifier.
 */
public record AbilityId(
        @NonNull CiaKey key
) implements CiaResourceId {

    public AbilityId {
        Objects.requireNonNull(key, "key is marked non-null but is null");
    }

    public static @NonNull AbilityId parse(String raw) {
        return new AbilityId(CiaKey.parse(raw));
    }

    public static @NonNull AbilityId of(CiaKey key) {
        return new AbilityId(key);
    }

    public static @NonNull AbilityId of(
            CiaNamespace namespace,
            String path
    ) {
        return new AbilityId(CiaKey.of(namespace, path));
    }

    @Override
    public @NonNull String toString() {
        return asString();
    }

}
