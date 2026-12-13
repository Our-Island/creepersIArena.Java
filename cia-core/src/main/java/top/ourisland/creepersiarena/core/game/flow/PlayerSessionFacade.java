package top.ourisland.creepersiarena.core.game.flow;

import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;
import org.slf4j.Logger;
import top.ourisland.creepersiarena.api.game.player.PlayerSession;
import top.ourisland.creepersiarena.api.game.player.PlayerSessionStore;
import top.ourisland.creepersiarena.api.job.JobId;
import top.ourisland.creepersiarena.core.game.lobby.item.LobbyItemService;
import top.ourisland.creepersiarena.paper.api.CiaIdPdcCodec;

import java.util.Objects;
import java.util.Optional;
import org.jspecify.annotations.NonNull;

/**
 * Internal helper that owns: - PlayerSession creation/lookup - Selected job persistence (PDC +
 * session) + default job fallback
 *
 * <p>Package-private: only used inside {@link GameFlow}.</p>
 */
final class PlayerSessionFacade {

    private final Logger log;
    private final PlayerSessionStore store;
    private final LobbyItemService lobbyItemService;

    private final NamespacedKey selectedJobKey;

    PlayerSessionFacade(
            @NonNull Plugin plugin,
            @NonNull Logger log,
            @NonNull PlayerSessionStore store,
            @NonNull LobbyItemService lobbyItemService
    ) {
        Objects.requireNonNull(plugin, "plugin is marked non-null but is null");
        Objects.requireNonNull(log, "log is marked non-null but is null");
        Objects.requireNonNull(store, "store is marked non-null but is null");
        Objects.requireNonNull(lobbyItemService, "lobbyItemService is marked non-null but is null");
        this.log = log;
        this.store = store;
        this.lobbyItemService = lobbyItemService;

        this.selectedJobKey = new NamespacedKey(plugin, "selected_job");
    }

    PlayerSession get(Player p) {
        return store.get(p);
    }

    PlayerSession getOrCreate(Player p) {
        return store.getOrCreate(p);
    }

    void remove(Player p) {
        store.remove(p);
    }

    PlayerSession ensureSession(Player p) {
        var s = store.getOrCreate(p);
        ensureSelectedJob(p, s);
        return s;
    }

    void ensureSelectedJob(Player player, PlayerSession session) {
        Optional.ofNullable(session.selectedJob())

                .or(() -> Optional.ofNullable(
                        CiaIdPdcCodec.read(
                                player.getPersistentDataContainer(),
                                selectedJobKey,
                                JobId::of
                        )
                ).filter(lobbyItemService::hasJobId))

                .or(() -> Optional.ofNullable(lobbyItemService.firstJobIdOrNull())
                        .filter(lobbyItemService::hasJobId)
                        .map(jobId -> {
                            persistSelectedJob(player, jobId);
                            return jobId;
                        })
                )

                .ifPresentOrElse(
                        session::selectedJob,
                        () -> log.warn(
                                "[Lobby] No available job to select for {}",
                                player.getName()
                        )
                );
    }

    void persistSelectedJob(Player p, JobId jobId) {
        if (jobId == null) {
            return;
        }
        CiaIdPdcCodec.write(p.getPersistentDataContainer(), selectedJobKey, jobId);
    }

}
