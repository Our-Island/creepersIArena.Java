package top.ourisland.creepersiarena.api.game.death;

import top.ourisland.creepersiarena.api.identity.CiaKey;
import top.ourisland.creepersiarena.api.identity.CiaResourceId;

import java.util.Objects;
import org.jspecify.annotations.NonNull;

public record DeathResolverId(
        @NonNull CiaKey key
) implements CiaResourceId {

    public DeathResolverId {
        Objects.requireNonNull(key, "key is marked non-null but is null");
    }

    public static @NonNull DeathResolverId parse(String raw) {
        return new DeathResolverId(CiaKey.parse(raw));
    }

}
