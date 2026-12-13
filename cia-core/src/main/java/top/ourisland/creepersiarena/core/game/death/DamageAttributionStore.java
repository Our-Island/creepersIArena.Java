package top.ourisland.creepersiarena.core.game.death;

import top.ourisland.creepersiarena.api.game.death.DeathAttribution;
import top.ourisland.creepersiarena.paper.adapter.CoreDeathCauseMapper;

import java.util.*;
import org.jspecify.annotations.NonNull;

public final class DamageAttributionStore {

    private static final long DEFAULT_VALID_TICKS = 600L;

    private final Map<UUID, DeathAttribution> attributions = new HashMap<>();
    private final long validTicks;
    private long currentTick;

    public DamageAttributionStore() {
        this(DEFAULT_VALID_TICKS);
    }

    public DamageAttributionStore(long validTicks) {
        this.validTicks = Math.max(1L, validTicks);
    }

    public long currentTick() {
        return currentTick;
    }

    public void record(
            @NonNull UUID victimId,
            @NonNull DeathAttribution attribution
    ) {
        Objects.requireNonNull(victimId, "victimId is marked non-null but is null");
        Objects.requireNonNull(attribution, "attribution is marked non-null but is null");
        attributions.put(victimId, attribution);
    }

    public DeathAttribution recordDamage(
            @NonNull UUID victimId,
            @NonNull DeathAttribution attribution
    ) {
        Objects.requireNonNull(victimId, "victimId is marked non-null but is null");
        Objects.requireNonNull(attribution, "attribution is marked non-null but is null");
        var effective = attribution;
        if (shouldCarryRecentAttacker(victimId, attribution)) {
            var recent = findRecent(victimId, attribution.tick()).orElse(null);
            if (recent != null) {
                effective = withRecentAttacker(attribution, recent);
            }
        }

        record(victimId, effective);
        return effective;
    }

    private boolean shouldCarryRecentAttacker(UUID victimId, DeathAttribution attribution) {
        return attribution.attackerId() == null
                && CoreDeathCauseMapper.isExplicitEnvironmentalDamage(attribution.bukkitCause())
                && findRecent(victimId, attribution.tick())
                .filter(recent -> recent.attackerId() != null)
                .filter(recent -> !recent.selfInflicted())
                .filter(recent -> !recent.attackerId().equals(victimId))
                .isPresent();
    }

    private DeathAttribution withRecentAttacker(
            DeathAttribution attribution,
            DeathAttribution recent
    ) {
        return new DeathAttribution(
                attribution.causeId(),
                recent.attackerId(),
                attribution.victimId(),
                false,
                recent.friendlyFire(),
                null,
                attribution.bukkitCause(),
                attribution.tick()
        );
    }

    public Optional<DeathAttribution> findRecent(UUID victimId, long currentTick) {
        if (victimId == null) {
            return Optional.empty();
        }

        var attribution = attributions.get(victimId);
        if (attribution == null) {
            return Optional.empty();
        }

        if (isExpired(attribution, currentTick)) {
            attributions.remove(victimId);
            return Optional.empty();
        }

        return Optional.of(attribution);
    }

    public void clear(UUID victimId) {
        if (victimId == null) {
            return;
        }
        attributions.remove(victimId);
    }

    public void clearAll() {
        attributions.clear();
    }

    public void tick(long currentTick) {
        this.currentTick = Math.max(this.currentTick, currentTick);
        attributions.entrySet().removeIf(
                entry -> isExpired(entry.getValue(), this.currentTick)
        );
    }

    private boolean isExpired(DeathAttribution attribution, long currentTick) {
        return currentTick - attribution.tick() > validTicks;
    }

}
