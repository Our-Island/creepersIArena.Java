package top.ourisland.creepersiarena.core.game.flow;

import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerKickEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.plugin.java.JavaPlugin;
import org.slf4j.Logger;
import top.ourisland.creepersiarena.paper.api.PaperTasks;

import java.util.Objects;
import org.jspecify.annotations.NonNull;

public final class PlayerConnectionListener implements Listener {

    private final JavaPlugin plugin;
    private final Logger log;
    private final PlayerActions flow;

    public PlayerConnectionListener(
            @NonNull JavaPlugin plugin,
            @NonNull Logger log,
            @NonNull PlayerActions flow
    ) {
        Objects.requireNonNull(plugin, "plugin is marked non-null but is null");
        Objects.requireNonNull(log, "log is marked non-null but is null");
        Objects.requireNonNull(flow, "flow is marked non-null but is null");
        this.plugin = plugin;
        this.log = log;
        this.flow = flow;
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onJoin(PlayerJoinEvent e) {
        var p = e.getPlayer();
        PaperTasks.of(plugin).later(
                p, (onlinePlayer, _) -> {
                    try {
                        log.info(
                                "[player] join: name={} uuid={}",
                                onlinePlayer.getName(),
                                onlinePlayer.getUniqueId()
                        );
                        flow.onPlayerJoinServer(onlinePlayer);
                    } catch (Throwable t) {
                        log.warn("[player] join failed: name={}", onlinePlayer.getName(), t);
                    }
                }, null, 1L
        );
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onQuit(PlayerQuitEvent e) {
        flow.onPlayerLeaveServer(e.getPlayer(), LeaveReason.QUIT);
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onKick(PlayerKickEvent e) {
        flow.onPlayerLeaveServer(e.getPlayer(), LeaveReason.KICK);
    }

}
