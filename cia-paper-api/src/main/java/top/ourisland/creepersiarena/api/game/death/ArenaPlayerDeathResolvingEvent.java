package top.ourisland.creepersiarena.api.game.death;

import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;

import java.util.Objects;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

/**
 * Fired after CIA resolves the semantic death result but before cleanup, stats, messages and mode
 * flow run.
 * <p>
 * Use this event when a feature needs pre-cleanup inventory/effect/player-state visibility. Use
 * {@link ArenaPlayerDeathResolvedEvent} for post-pipeline notifications.
 */
public final class ArenaPlayerDeathResolvingEvent extends Event {

    private static final HandlerList HANDLER_LIST = new HandlerList();

    private final Player victim;
    private final @Nullable Player killer;
    private final DeathResult result;

    public ArenaPlayerDeathResolvingEvent(
            @NonNull Player victim,
            @Nullable Player killer,
            @NonNull DeathResult result
    ) {
        Objects.requireNonNull(victim, "victim is marked non-null but is null");
        Objects.requireNonNull(result, "result is marked non-null but is null");
        this.victim = victim;
        this.killer = killer;
        this.result = result;
    }

    public static HandlerList getHandlerList() {
        return HANDLER_LIST;
    }

    @Override
    public @NonNull HandlerList getHandlers() {
        return HANDLER_LIST;
    }

    public Player victim() {
        return victim;
    }

    public @Nullable Player killer() {
        return killer;
    }

    public DeathResult result() {
        return result;
    }

}
