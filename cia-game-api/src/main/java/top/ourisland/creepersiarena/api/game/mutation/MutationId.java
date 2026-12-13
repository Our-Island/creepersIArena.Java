package top.ourisland.creepersiarena.api.game.mutation;

import top.ourisland.creepersiarena.api.identity.CiaKey;
import top.ourisland.creepersiarena.api.identity.CiaNamespace;
import top.ourisland.creepersiarena.api.identity.CiaResourceId;

import java.util.Objects;
import org.jspecify.annotations.NonNull;

/**
 * Domain-specific globally namespaced resource identifier.
 */
public record MutationId(
        @NonNull CiaKey key
) implements CiaResourceId {

    public static final MutationId NONE = parse("core:none");

    public MutationId {
        Objects.requireNonNull(key, "key is marked non-null but is null");
    }

    public static @NonNull MutationId parse(String raw) {
        return new MutationId(CiaKey.parse(raw));
    }

    public static @NonNull MutationId of(CiaKey key) {
        return new MutationId(key);
    }

    public static @NonNull MutationId of(
            CiaNamespace namespace,
            String path
    ) {
        return new MutationId(CiaKey.of(namespace, path));
    }

    public boolean isNone() {
        return NONE.equals(this);
    }

    @Override
    public @NonNull String toString() {
        return asString();
    }

}
