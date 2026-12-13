package top.ourisland.creepersiarena.api.game.death;

import org.bukkit.entity.Player;

import java.util.Objects;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

public record DeathResult(
        @NonNull Player victim,
        @Nullable Player killer,
        @NonNull DeathCauseId causeId,
        boolean selfKill,
        boolean hasKiller,
        int killerStreakAfterKill,
        int victimStreakBeforeDeath,
        @NonNull DeathMessageLabel label
) {

    public DeathResult {
        Objects.requireNonNull(victim, "victim is marked non-null but is null");
        Objects.requireNonNull(causeId, "causeId is marked non-null but is null");
        Objects.requireNonNull(label, "label is marked non-null but is null");
        if (hasKiller && killer == null) {
            throw new IllegalArgumentException("killer is required when hasKiller is true");
        }
        if (!hasKiller && killer != null) {
            throw new IllegalArgumentException("killer must be null when hasKiller is false");
        }
    }

}
