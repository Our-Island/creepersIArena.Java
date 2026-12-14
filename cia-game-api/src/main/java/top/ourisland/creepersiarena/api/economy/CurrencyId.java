package top.ourisland.creepersiarena.api.economy;

import top.ourisland.creepersiarena.api.identity.CiaResourceId;
import top.ourisland.creepersiarena.game.api.ContentId;
import top.ourisland.creepersiarena.game.api.Namespace;

import java.util.Objects;
import org.jspecify.annotations.NonNull;

/**
 * Domain-specific globally namespaced resource identifier.
 */
public record CurrencyId(
        @NonNull ContentId key
) implements CiaResourceId {

    public CurrencyId {
        Objects.requireNonNull(key, "key is marked non-null but is null");
    }

    public static @NonNull CurrencyId parse(String raw) {
        return new CurrencyId(ContentId.parse(raw));
    }

    public static @NonNull CurrencyId of(ContentId key) {
        return new CurrencyId(key);
    }

    public static @NonNull CurrencyId of(
            Namespace namespace,
            String path
    ) {
        return new CurrencyId(new ContentId(namespace, path));
    }

    @Override
    public @NonNull String toString() {
        return asString();
    }

}
