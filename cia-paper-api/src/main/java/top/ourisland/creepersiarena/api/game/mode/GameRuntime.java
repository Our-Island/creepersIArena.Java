package top.ourisland.creepersiarena.api.game.mode;

import top.ourisland.creepersiarena.api.config.IGameConfigView;
import top.ourisland.creepersiarena.api.game.player.PlayerSessionStore;

import java.util.Objects;
import java.util.function.Function;
import java.util.function.Supplier;
import org.jspecify.annotations.NonNull;

/**
 * Minimal runtime environment exposed to mode rules, timelines and player-flow hooks.
 * <p>
 * This type is part of the extension API, so it intentionally exposes only stable runtime surfaces.
 * Extensions that need optional platform services should resolve them by type instead of depending
 * on concrete bootstrap classes.
 */
public final class GameRuntime {

    private final Supplier<? extends IGameConfigView> cfg;
    private final PlayerSessionStore sessionStore;
    private final Function<Class<?>, Object> serviceResolver;

    public GameRuntime(
            @NonNull Supplier<? extends IGameConfigView> cfg,
            @NonNull PlayerSessionStore sessionStore
    ) {
        this(cfg, sessionStore, ignored -> null);
        Objects.requireNonNull(cfg, "cfg is marked non-null but is null");
        Objects.requireNonNull(sessionStore, "sessionStore is marked non-null but is null");
    }

    public GameRuntime(
            @NonNull Supplier<? extends IGameConfigView> cfg,
            @NonNull PlayerSessionStore sessionStore,
            @NonNull Function<Class<?>, Object> serviceResolver
    ) {
        Objects.requireNonNull(cfg, "cfg is marked non-null but is null");
        Objects.requireNonNull(sessionStore, "sessionStore is marked non-null but is null");
        Objects.requireNonNull(serviceResolver, "serviceResolver is marked non-null but is null");
        this.cfg = cfg;
        this.sessionStore = sessionStore;
        this.serviceResolver = serviceResolver;
    }

    public IGameConfigView cfg() {
        return cfg.get();
    }

    public PlayerSessionStore sessionStore() {
        return sessionStore;
    }

    public <T> T requireService(Class<T> type) {
        T service = getService(type);
        if (service == null) {
            throw new IllegalStateException(
                    "Required game runtime service not found: " + type.getName());
        }
        return service;
    }

    public <T> T getService(Class<T> type) {
        if (type == null) {
            return null;
        }
        Object service = serviceResolver.apply(type);
        return type.isInstance(service)
                ? type.cast(service)
                : null;
    }

}
