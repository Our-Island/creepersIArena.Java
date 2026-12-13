package top.ourisland.creepersiarena.core.game.lobby;

import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.plugin.Plugin;
import org.slf4j.Logger;
import top.ourisland.creepersiarena.api.game.player.PlayerSessionStore;
import top.ourisland.creepersiarena.api.game.player.PlayerState;
import top.ourisland.creepersiarena.core.game.flow.PlayerActions;
import top.ourisland.creepersiarena.paper.api.PaperTasks;
import top.ourisland.creepersiarena.paper.api.Task;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class LobbyEntryListener implements Listener {

    private final Plugin plugin;
    private final Logger log;
    private final LobbyService lobbyService;
    private final PlayerSessionStore store;
    private final PlayerActions flow;

    private final Map<UUID, Task> pending = new ConcurrentHashMap<>();

    public LobbyEntryListener(
            Plugin plugin,
            Logger log,
            LobbyService lobbyService,
            PlayerSessionStore store,
            PlayerActions flow
    ) {
        this.plugin = plugin;
        this.log = log;
        this.lobbyService = lobbyService;
        this.store = store;
        this.flow = flow;
    }

    @EventHandler(ignoreCancelled = true)
    public void onMove(PlayerMoveEvent e) {
        var p = e.getPlayer();
        var s = store.get(p);
        if (s == null) {
            return;
        }

        if (s.state() != PlayerState.HUB) {
            cancel(p.getUniqueId());
            return;
        }

        if (!flow.allowsHubEntrance(p)) {
            cancel(p.getUniqueId());
            return;
        }

        var zone = lobbyService.entryZone("hub");
        if (zone == null || zone.timeMs() <= 0) {
            cancel(p.getUniqueId());
            return;
        }

        var in = zone.contains(p.getLocation());
        var id = p.getUniqueId();

        if (!in) {
            cancel(id);
            return;
        }

        if (pending.containsKey(id)) {
            return;
        }

        var ticks = Math.max(1L, (long) Math.ceil(zone.timeMs() / 50.0));
        var task = PaperTasks.of(plugin).later(
                p, (now, handle) -> {
                    if (!pending.remove(id, handle) || !now.isOnline()) {
                        return;
                    }

                    var ss = store.get(now);
                    if (ss == null || ss.state() != PlayerState.HUB) {
                        return;
                    }
                    if (!flow.allowsHubEntrance(now)) {
                        return;
                    }

                    var z2 = lobbyService.entryZone("hub");
                    if (z2 == null || !z2.contains(now.getLocation())) {
                        return;
                    }

                    log.info(
                            "[LobbyEntry] join game triggered: name={} stayedMs={}",
                            now.getName(),
                            zone.timeMs()
                    );
                    flow.requestJoinFromHubEntrance(now);
                }, null, ticks
        );

        pending.put(id, task);
        task.completion().whenComplete((_, _) -> pending.remove(id, task));
        log.debug(
                "[LobbyEntry] countdown started: name={} timeMs={} ticks={}",
                p.getName(),
                zone.timeMs(),
                ticks
        );
    }

    private void cancel(UUID id) {
        var t = pending.remove(id);
        if (t != null) {
            t.close();
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent e) {
        cancel(e.getPlayer().getUniqueId());
    }

    public void cancelAll() {
        pending.forEach((_, value) -> {
            try {
                value.close();
            } catch (Throwable _) {
            }
        });
        pending.clear();
    }

}
