package top.ourisland.creepersiarena.api.game.death;

import top.ourisland.creepersiarena.api.identity.CiaResourceId;
import top.ourisland.creepersiarena.api.skill.SkillId;
import top.ourisland.creepersiarena.game.api.ContentId;
import top.ourisland.creepersiarena.game.api.Namespace;

import java.util.Objects;
import org.jspecify.annotations.NonNull;

/**
 * Stable, globally namespaced death cause identifier.
 */
public record DeathCauseId(
        @NonNull ContentId key
) implements CiaResourceId {

    public DeathCauseId {
        Objects.requireNonNull(key, "key is marked non-null but is null");
    }

    public static @NonNull DeathCauseId parse(String raw) {
        return new DeathCauseId(ContentId.parse(raw));
    }

    public static @NonNull DeathCauseId of(ContentId key) {
        return new DeathCauseId(key);
    }

    public static @NonNull DeathCauseId accident(String path) {
        return of(Namespace.CORE, "accident/" + path);
    }

    public static @NonNull DeathCauseId of(
            Namespace namespace,
            String path
    ) {
        return new DeathCauseId(new ContentId(namespace, path));
    }

    public static @NonNull DeathCauseId combat(String path) {
        return of(Namespace.CORE, "combat/" + path);
    }

    public static @NonNull DeathCauseId skill(@NonNull SkillId skillId) {
        Objects.requireNonNull(skillId, "skillId is marked non-null but is null");
        return of(skillId.namespace(), "skill/" + skillId.path());
    }

    public static @NonNull DeathCauseId custom(
            Namespace namespace,
            String path
    ) {
        return of(namespace, path);
    }

    @Override
    public @NonNull String toString() {
        return asString();
    }

}
