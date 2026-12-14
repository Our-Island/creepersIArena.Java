package top.ourisland.creepersiarena.api.game.death;

import top.ourisland.creepersiarena.api.identity.CiaResourceId;
import top.ourisland.creepersiarena.game.api.ContentId;

import java.util.Objects;
import org.jspecify.annotations.NonNull;

public record DeathResolverId(
        @NonNull ContentId key
) implements CiaResourceId {

    public DeathResolverId {
        Objects.requireNonNull(key, "key is marked non-null but is null");
    }

    public static @NonNull DeathResolverId parse(String raw) {
        return new DeathResolverId(ContentId.parse(raw));
    }

}
