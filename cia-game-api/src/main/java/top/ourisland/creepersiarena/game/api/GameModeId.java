package top.ourisland.creepersiarena.game.api;

import top.ourisland.creepersiarena.api.identity.CiaResourceId;

import org.jspecify.annotations.NonNull;

import static java.util.Objects.requireNonNull;

/**
 * Domain-specific globally namespaced resource identifier.
 */
public record GameModeId(
        @NonNull ContentId key
) implements CiaResourceId {

    public GameModeId {
        requireNonNull(key, "key is marked non-null but is null");
    }

    public static @NonNull GameModeId parse(String raw) {
        return new GameModeId(ContentId.parse(raw));
    }

    @Override
    public @NonNull String toString() {
        return asString();
    }

}
