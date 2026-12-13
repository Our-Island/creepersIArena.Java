package top.ourisland.creepersiarena.api.economy.store;

import top.ourisland.creepersiarena.api.identity.CiaKey;
import top.ourisland.creepersiarena.api.identity.CiaNamespace;
import top.ourisland.creepersiarena.api.identity.CiaResourceId;

import java.util.Objects;
import org.jspecify.annotations.NonNull;

/**
 * Domain-specific globally namespaced resource identifier.
 */
public record StoreItemId(
        @NonNull CiaKey key
) implements CiaResourceId {

    public StoreItemId {
        Objects.requireNonNull(key, "key is marked non-null but is null");
    }

    public static @NonNull StoreItemId parse(String raw) {
        return new StoreItemId(CiaKey.parse(raw));
    }

    public static @NonNull StoreItemId of(CiaKey key) {
        return new StoreItemId(key);
    }

    public static @NonNull StoreItemId of(
            CiaNamespace namespace,
            String path
    ) {
        return new StoreItemId(CiaKey.of(namespace, path));
    }

    @Override
    public @NonNull String toString() {
        return asString();
    }

}
