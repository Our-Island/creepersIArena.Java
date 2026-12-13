package top.ourisland.creepersiarena.core.game.flow;

import net.kyori.adventure.text.Component;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.slf4j.Logger;
import top.ourisland.creepersiarena.api.game.GameSession;
import top.ourisland.creepersiarena.api.game.mode.GameRuntime;
import top.ourisland.creepersiarena.api.game.mode.IModePlayerFlow;
import top.ourisland.creepersiarena.api.game.mode.context.ModePlayerContext;
import top.ourisland.creepersiarena.api.game.player.PlayerState;
import top.ourisland.creepersiarena.core.config.model.GlobalConfig;
import top.ourisland.creepersiarena.core.game.lobby.LobbyService;
import top.ourisland.creepersiarena.core.game.lobby.item.LobbyItemService;
import top.ourisland.creepersiarena.paper.api.Msg;

import java.util.Objects;
import java.util.function.Supplier;
import org.jspecify.annotations.NonNull;

/**
 * Internal component: only generic player stage transitions.
 * <p>
 * This class must not know built-in modes such as battle or steal. Mode-specific spawn/loadout/UI
 * behaviour is delegated to {@link IModePlayerFlow}.
 */
final class PlayerStageTransitions {

    private final Logger log;
    private final PlayerSessionFacade sessions;

    private final LobbyItemService lobbyItemService;
    private final LobbyService lobbyService;
    private final Supplier<GlobalConfig> cfg;
    private final PlayerModeLobbyHooks lobbyHooks;

    PlayerStageTransitions(
            @NonNull Logger log,
            @NonNull PlayerSessionFacade sessions,
            @NonNull LobbyItemService lobbyItemService,
            @NonNull LobbyService lobbyService,
            @NonNull Supplier<GlobalConfig> cfg,
            @NonNull PlayerModeLobbyHooks lobbyHooks
    ) {
        Objects.requireNonNull(log, "log is marked non-null but is null");
        Objects.requireNonNull(sessions, "sessions is marked non-null but is null");
        Objects.requireNonNull(lobbyItemService, "lobbyItemService is marked non-null but is null");
        Objects.requireNonNull(lobbyService, "lobbyService is marked non-null but is null");
        Objects.requireNonNull(cfg, "cfg is marked non-null but is null");
        Objects.requireNonNull(lobbyHooks, "lobbyHooks is marked non-null but is null");
        this.log = log;
        this.sessions = sessions;
        this.lobbyItemService = lobbyItemService;
        this.lobbyService = lobbyService;
        this.cfg = cfg;
        this.lobbyHooks = lobbyHooks;
    }

    void toHub(Player p) {
        var session = sessions.ensureSession(p);

        session.state(PlayerState.HUB);
        session.respawnSecondsRemaining(0);

        p.setGameMode(GameMode.ADVENTURE);

        var to = hubAnchor();
        teleportAsync(p, to, "HUB");

        lobbyItemService.applyHubKit(
                p,
                session,
                cfg.get(),
                lobbyHooks.selectableTeams(p, session),
                lobbyHooks.showJobSelector(p, session)
        );
        lobbyHooks.decorateLobbyInventory(p, session, p.getInventory());

        log.debug(
                "[Transitions] {} -> HUB (job={}, team={}, page={})",
                p.getName(),
                session.selectedJob() == null
                        ? "null"
                        : session.selectedJob().asString(),
                session.selectedTeam(),
                session.lobbyJobPage()
        );
    }

    Location hubAnchor() {
        return lobbyService.lobbyAnchor("hub");
    }

    private void teleportAsync(
            Player p,
            Location to,
            String reason
    ) {
        if (p == null || to == null) {
            return;
        }

        var f = p.teleportAsync(to);
        f.thenAccept(success -> {
            if (!success) {
                log.warn(
                        "[Transitions] teleportAsync failed: player={} reason={} to={}",
                        p.getName(),
                        reason,
                        to
                );
            }
        }).exceptionally(t -> {
            log.warn(
                    "[Transitions] teleportAsync error: player={} reason={} to={}",
                    p.getName(),
                    reason,
                    to,
                    t
            );
            return null;
        });
    }

    void toRespawnLobby(Player p, int seconds) {
        var session = sessions.ensureSession(p);

        session.state(PlayerState.RESPAWN);
        session.respawnSecondsRemaining(Math.max(0, seconds));

        p.setGameMode(GameMode.ADVENTURE);

        var to = deathAnchor();
        teleportAsync(p, to, "RESPAWN");

        lobbyItemService.applyDeathKit(
                p,
                session,
                cfg.get(),
                lobbyHooks.showJobSelector(p, session)
        );
        lobbyHooks.decorateLobbyInventory(p, session, p.getInventory());

        log.debug("[Transitions] {} -> RESPAWN ({}s)", p.getName(), seconds);
    }

    Location deathAnchor() {
        return lobbyService.lobbyAnchor("death");
    }

    void toSpectate(Player p, Location where) {
        if (where != null) {
            teleportAsync(p, where, "SPECTATE(where)");
        }
        toSpectate(p);
    }

    void toSpectate(Player p) {
        var session = sessions.ensureSession(p);
        session.state(PlayerState.SPECTATE);
        session.respawnSecondsRemaining(0);

        p.setGameMode(GameMode.SPECTATOR);
        Msg.actionBar(p, Component.text("你现在是旁观者"));

        log.debug("[Transitions] {} -> SPECTATE", p.getName());
    }

    void enterGame(
            Player p,
            GameSession g,
            GameRuntime runtime,
            IModePlayerFlow playerFlow
    ) {
        var session = sessions.ensureSession(p);
        session.state(PlayerState.IN_GAME);
        session.respawnSecondsRemaining(0);

        var flow = playerFlow == null
                ? IModePlayerFlow.DEFAULT
                : playerFlow;
        var fallback = hubAnchor();
        var ctx = new ModePlayerContext(runtime, g, p, session, fallback);

        var loc = flow.spawnLocation(ctx);
        if (loc == null) {
            loc = fallback;
        }
        teleportAsync(
                p,
                loc,
                "ENTER_GAME(mode=" + (
                        g == null
                                ? "null"
                                : g.mode()
                ) + ")"
        );

        try {
            flow.onEnterGame(ctx);
        } catch (Throwable t) {
            log.warn(
                    "[Transitions] mode player-flow failed: player={} mode={} err={}",
                    p.getName(),
                    g == null
                            ? "null"
                            : g.mode(),
                    t.getMessage(),
                    t
            );
        }

        log.debug(
                "[Transitions] {} -> IN_GAME (mode={} arena={})",
                p.getName(),
                g == null
                        ? "null"
                        : g.mode(),
                g == null || g.arena() == null
                        ? "null"
                        : g.arena().id()
        );
    }

    Location gameSpawn(
            GameSession g,
            GameRuntime runtime,
            IModePlayerFlow playerFlow,
            Player p
    ) {
        if (g == null || p == null) {
            return hubAnchor();
        }

        var session = sessions.ensureSession(p);
        var flow = playerFlow == null
                ? IModePlayerFlow.DEFAULT
                : playerFlow;
        var ctx = new ModePlayerContext(runtime, g, p, session, hubAnchor());
        var loc = flow.spawnLocation(ctx);

        return loc == null
                ? hubAnchor()
                : loc;
    }

}
