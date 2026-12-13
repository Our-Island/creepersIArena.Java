package top.ourisland.creepersiarena.core.game.death;

import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import top.ourisland.creepersiarena.api.game.player.PlayerSessionStore;
import top.ourisland.creepersiarena.core.game.flow.GameFlow;

import java.util.Objects;
import org.jspecify.annotations.NonNull;

public final class ArenaDeathListener implements Listener {

    private final PlayerSessionStore store;
    private final DeathResolutionService deathResolutionService;
    private final GameFlow flow;

    public ArenaDeathListener(
            @NonNull PlayerSessionStore store,
            @NonNull DeathResolutionService deathResolutionService,
            @NonNull GameFlow flow
    ) {
        Objects.requireNonNull(store, "store is marked non-null but is null");
        Objects.requireNonNull(
                deathResolutionService,
                "deathResolutionService is marked non-null but is null"
        );
        Objects.requireNonNull(flow, "flow is marked non-null but is null");
        this.store = store;
        this.deathResolutionService = deathResolutionService;
        this.flow = flow;
    }

    @EventHandler
    public void onDeath(PlayerDeathEvent event) {
        deathResolutionService.handleDeath(event);
    }

    @EventHandler
    public void onRespawn(PlayerRespawnEvent event) {
        var player = event.getPlayer();
        var session = store.get(player);
        if (session == null) {
            return;
        }

        flow.onPlayerRespawnEvent(player, event::setRespawnLocation);
    }

}
