package top.ourisland.creepersiarena.api.economy.store;

import top.ourisland.creepersiarena.api.identity.CiaKey;
import top.ourisland.creepersiarena.api.identity.CiaNamespace;
import top.ourisland.creepersiarena.api.identity.CiaResourceId;

import java.util.Objects;
import org.jspecify.annotations.NonNull;

/**
 * Domain-specific globally namespaced resource identifier.
 */
public record StoreId(
        @NonNull CiaKey key
) implements CiaResourceId {

    public StoreId {
        Objects.requireNonNull(key, "key is marked non-null but is null");
    }

    public static @NonNull StoreId parse(String raw) {
        return new StoreId(CiaKey.parse(raw));
    }

    public static @NonNull StoreId of(CiaKey key) {
        return new StoreId(key);
    }

    public static @NonNull StoreId of(
            CiaNamespace namespace,
            String path
    ) {
        return new StoreId(CiaKey.of(namespace, path));
    }

    @Override
    public @NonNull String toString() {
        return asString();
    }

}
