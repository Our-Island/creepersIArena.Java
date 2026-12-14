package top.ourisland.creepersiarena.api.game.mutation;

import top.ourisland.creepersiarena.api.identity.CiaResourceId;
import top.ourisland.creepersiarena.game.api.ContentId;
import top.ourisland.creepersiarena.game.api.Namespace;

import java.util.Objects;
import org.jspecify.annotations.NonNull;

/**
 * Domain-specific globally namespaced resource identifier.
 */
public record MutationId(
        @NonNull ContentId key
) implements CiaResourceId {

    public static final MutationId NONE = parse("core:none");

    public MutationId {
        Objects.requireNonNull(key, "key is marked non-null but is null");
    }

    public static @NonNull MutationId parse(String raw) {
        return new MutationId(ContentId.parse(raw));
    }

    public static @NonNull MutationId of(ContentId key) {
        return new MutationId(key);
    }

    public static @NonNull MutationId of(
            Namespace namespace,
            String path
    ) {
        return new MutationId(new ContentId(namespace, path));
    }

    public boolean isNone() {
        return NONE.equals(this);
    }

    @Override
    public @NonNull String toString() {
        return asString();
    }

}
