package top.ourisland.creepersiarena.api.economy.store;

import top.ourisland.creepersiarena.api.identity.CiaResourceId;
import top.ourisland.creepersiarena.game.api.ContentId;
import top.ourisland.creepersiarena.game.api.Namespace;

import java.util.Objects;
import org.jspecify.annotations.NonNull;

/**
 * Domain-specific globally namespaced resource identifier.
 */
public record StoreItemId(
        @NonNull ContentId key
) implements CiaResourceId {

    public StoreItemId {
        Objects.requireNonNull(key, "key is marked non-null but is null");
    }

    public static @NonNull StoreItemId parse(String raw) {
        return new StoreItemId(ContentId.parse(raw));
    }

    public static @NonNull StoreItemId of(ContentId key) {
        return new StoreItemId(key);
    }

    public static @NonNull StoreItemId of(
            Namespace namespace,
            String path
    ) {
        return new StoreItemId(new ContentId(namespace, path));
    }

    @Override
    public @NonNull String toString() {
        return asString();
    }

}
