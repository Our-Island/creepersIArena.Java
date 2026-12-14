package top.ourisland.creepersiarena.api.economy.cosmetic;

import top.ourisland.creepersiarena.api.identity.CiaResourceId;
import top.ourisland.creepersiarena.game.api.ContentId;
import top.ourisland.creepersiarena.game.api.Namespace;

import java.util.Objects;
import org.jspecify.annotations.NonNull;

/**
 * Domain-specific globally namespaced resource identifier.
 */
public record CosmeticId(
        @NonNull ContentId key
) implements CiaResourceId {

    public CosmeticId {
        Objects.requireNonNull(key, "key is marked non-null but is null");
    }

    public static @NonNull CosmeticId parse(String raw) {
        return new CosmeticId(ContentId.parse(raw));
    }

    public static @NonNull CosmeticId of(ContentId key) {
        return new CosmeticId(key);
    }

    public static @NonNull CosmeticId of(
            Namespace namespace,
            String path
    ) {
        return new CosmeticId(new ContentId(namespace, path));
    }

    @Override
    public @NonNull String toString() {
        return asString();
    }

}
