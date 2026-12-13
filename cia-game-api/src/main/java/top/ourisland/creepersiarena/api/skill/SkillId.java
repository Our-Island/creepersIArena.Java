package top.ourisland.creepersiarena.api.skill;

import top.ourisland.creepersiarena.api.identity.CiaKey;
import top.ourisland.creepersiarena.api.identity.CiaNamespace;
import top.ourisland.creepersiarena.api.identity.CiaResourceId;

import java.util.Objects;
import org.jspecify.annotations.NonNull;

/**
 * Domain-specific globally namespaced resource identifier.
 */
public record SkillId(
        @NonNull CiaKey key
) implements CiaResourceId {

    public SkillId {
        Objects.requireNonNull(key, "key is marked non-null but is null");
    }

    public static @NonNull SkillId parse(String raw) {
        return new SkillId(CiaKey.parse(raw));
    }

    public static @NonNull SkillId of(CiaKey key) {
        return new SkillId(key);
    }

    public static @NonNull SkillId of(
            CiaNamespace namespace,
            String path
    ) {
        return new SkillId(CiaKey.of(namespace, path));
    }

    @Override
    public @NonNull String toString() {
        return asString();
    }

}
