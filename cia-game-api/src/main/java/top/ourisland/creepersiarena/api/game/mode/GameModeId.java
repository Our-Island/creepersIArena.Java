package top.ourisland.creepersiarena.api.game.mode;

import top.ourisland.creepersiarena.api.identity.CiaKey;
import top.ourisland.creepersiarena.api.identity.CiaNamespace;
import top.ourisland.creepersiarena.api.identity.CiaResourceId;

import java.util.Objects;
import org.jspecify.annotations.NonNull;

/**
 * Domain-specific globally namespaced resource identifier.
 */
public record GameModeId(
        @NonNull CiaKey key
) implements CiaResourceId {

    public GameModeId {
        Objects.requireNonNull(key, "key is marked non-null but is null");
    }

    public static @NonNull GameModeId parse(String raw) {
        return new GameModeId(CiaKey.parse(raw));
    }

    public static @NonNull GameModeId of(CiaKey key) {
        return new GameModeId(key);
    }

    public static @NonNull GameModeId of(
            CiaNamespace namespace,
            String path
    ) {
        return new GameModeId(CiaKey.of(namespace, path));
    }

    @Override
    public @NonNull String toString() {
        return asString();
    }

}
