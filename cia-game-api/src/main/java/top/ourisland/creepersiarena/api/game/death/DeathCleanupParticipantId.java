package top.ourisland.creepersiarena.api.game.death;

import top.ourisland.creepersiarena.api.identity.CiaResourceId;
import top.ourisland.creepersiarena.game.api.ContentId;

import java.util.Objects;
import org.jspecify.annotations.NonNull;

public record DeathCleanupParticipantId(
        @NonNull ContentId key
) implements CiaResourceId {

    public DeathCleanupParticipantId {
        Objects.requireNonNull(key, "key is marked non-null but is null");
    }

    public static @NonNull DeathCleanupParticipantId parse(String raw) {
        return new DeathCleanupParticipantId(ContentId.parse(raw));
    }

}
