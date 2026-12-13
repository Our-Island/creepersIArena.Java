package top.ourisland.creepersiarena.api.game.death;

import org.bukkit.event.entity.EntityDamageEvent;
import top.ourisland.creepersiarena.api.skill.SkillId;

import java.util.Objects;
import java.util.UUID;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

public record DeathAttribution(
        @NonNull DeathCauseId causeId,
        @Nullable UUID attackerId,
        @Nullable UUID victimId,
        boolean selfInflicted,
        boolean friendlyFire,
        @Nullable SkillId sourceSkillId,
        EntityDamageEvent.@NonNull DamageCause bukkitCause,
        long tick
) {

    public DeathAttribution {
        Objects.requireNonNull(causeId, "causeId is marked non-null but is null");
        Objects.requireNonNull(bukkitCause, "bukkitCause is marked non-null but is null");
    }

}
