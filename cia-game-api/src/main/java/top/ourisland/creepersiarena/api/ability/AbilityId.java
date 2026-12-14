package top.ourisland.creepersiarena.api.ability;

import top.ourisland.creepersiarena.api.identity.CiaResourceId;
import top.ourisland.creepersiarena.game.api.ContentId;
import top.ourisland.creepersiarena.game.api.Namespace;

import java.util.Objects;
import org.jspecify.annotations.NonNull;

/**
 * Domain-specific globally namespaced resource identifier.
 */
public record AbilityId(
        @NonNull ContentId key
) implements CiaResourceId {

    public AbilityId {
        Objects.requireNonNull(key, "key is marked non-null but is null");
    }

    public static @NonNull AbilityId parse(String raw) {
        return new AbilityId(ContentId.parse(raw));
    }

    public static @NonNull AbilityId of(ContentId key) {
        return new AbilityId(key);
    }

    public static @NonNull AbilityId of(
            Namespace namespace,
            String path
    ) {
        return new AbilityId(new ContentId(namespace, path));
    }

    @Override
    public @NonNull String toString() {
        return asString();
    }

}
