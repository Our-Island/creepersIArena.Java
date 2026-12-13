package top.ourisland.creepersiarena.api.economy.cosmetic;

import top.ourisland.creepersiarena.api.identity.CiaKey;
import top.ourisland.creepersiarena.api.identity.CiaNamespace;
import top.ourisland.creepersiarena.api.identity.CiaResourceId;

import java.util.Objects;
import org.jspecify.annotations.NonNull;

/**
 * Domain-specific globally namespaced resource identifier.
 */
public record CosmeticId(
        @NonNull CiaKey key
) implements CiaResourceId {

    public CosmeticId {
        Objects.requireNonNull(key, "key is marked non-null but is null");
    }

    public static @NonNull CosmeticId parse(String raw) {
        return new CosmeticId(CiaKey.parse(raw));
    }

    public static @NonNull CosmeticId of(CiaKey key) {
        return new CosmeticId(key);
    }

    public static @NonNull CosmeticId of(
            CiaNamespace namespace,
            String path
    ) {
        return new CosmeticId(CiaKey.of(namespace, path));
    }

    @Override
    public @NonNull String toString() {
        return asString();
    }

}
