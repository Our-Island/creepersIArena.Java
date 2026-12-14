package top.ourisland.creepersiarena.api.skill;

import top.ourisland.creepersiarena.api.identity.CiaResourceId;
import top.ourisland.creepersiarena.game.api.ContentId;
import top.ourisland.creepersiarena.game.api.Namespace;

import java.util.Objects;
import org.jspecify.annotations.NonNull;

/**
 * Domain-specific globally namespaced resource identifier.
 */
public record SkillId(
        @NonNull ContentId key
) implements CiaResourceId {

    public SkillId {
        Objects.requireNonNull(key, "key is marked non-null but is null");
    }

    public static @NonNull SkillId parse(String raw) {
        return new SkillId(ContentId.parse(raw));
    }

    public static @NonNull SkillId of(ContentId key) {
        return new SkillId(key);
    }

    public static @NonNull SkillId of(
            Namespace namespace,
            String path
    ) {
        return new SkillId(new ContentId(namespace, path));
    }

    @Override
    public @NonNull String toString() {
        return asString();
    }

}
