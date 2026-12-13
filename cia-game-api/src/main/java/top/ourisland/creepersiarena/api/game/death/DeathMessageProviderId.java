package top.ourisland.creepersiarena.api.game.death;

import top.ourisland.creepersiarena.api.identity.CiaKey;
import top.ourisland.creepersiarena.api.identity.CiaResourceId;

import java.util.Objects;
import org.jspecify.annotations.NonNull;

public record DeathMessageProviderId(
        @NonNull CiaKey key
) implements CiaResourceId {

    public DeathMessageProviderId {
        Objects.requireNonNull(key, "key is marked non-null but is null");
    }

    public static @NonNull DeathMessageProviderId parse(String raw) {
        return new DeathMessageProviderId(CiaKey.parse(raw));
    }

}
