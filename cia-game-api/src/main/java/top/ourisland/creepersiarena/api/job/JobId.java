package top.ourisland.creepersiarena.api.job;

import top.ourisland.creepersiarena.api.identity.CiaResourceId;
import top.ourisland.creepersiarena.game.api.ContentId;
import top.ourisland.creepersiarena.game.api.Namespace;

import java.util.Objects;
import org.jspecify.annotations.NonNull;

/**
 * Domain-specific globally namespaced resource identifier.
 */
public record JobId(
        @NonNull ContentId key
) implements CiaResourceId {

    public JobId {
        Objects.requireNonNull(key, "key is marked non-null but is null");
    }

    public static @NonNull JobId parse(String raw) {
        return new JobId(ContentId.parse(raw));
    }

    public static @NonNull JobId of(ContentId key) {
        return new JobId(key);
    }

    public static @NonNull JobId of(
            Namespace namespace,
            String path
    ) {
        return new JobId(new ContentId(namespace, path));
    }

    @Override
    public @NonNull String toString() {
        return asString();
    }

}
