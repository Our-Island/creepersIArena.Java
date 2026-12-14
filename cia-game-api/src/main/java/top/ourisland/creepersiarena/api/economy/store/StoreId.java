package top.ourisland.creepersiarena.api.economy.store;

import top.ourisland.creepersiarena.api.identity.CiaResourceId;
import top.ourisland.creepersiarena.game.api.ContentId;
import top.ourisland.creepersiarena.game.api.Namespace;

import java.util.Objects;
import org.jspecify.annotations.NonNull;

/**
 * Domain-specific globally namespaced resource identifier.
 */
public record StoreId(
        @NonNull ContentId key
) implements CiaResourceId {

    public StoreId {
        Objects.requireNonNull(key, "key is marked non-null but is null");
    }

    public static @NonNull StoreId parse(String raw) {
        return new StoreId(ContentId.parse(raw));
    }

    public static @NonNull StoreId of(ContentId key) {
        return new StoreId(key);
    }

    public static @NonNull StoreId of(
            Namespace namespace,
            String path
    ) {
        return new StoreId(new ContentId(namespace, path));
    }

    @Override
    public @NonNull String toString() {
        return asString();
    }

}
