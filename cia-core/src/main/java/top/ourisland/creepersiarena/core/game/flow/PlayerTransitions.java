package top.ourisland.creepersiarena.core.game.flow;

import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;
import org.slf4j.Logger;
import top.ourisland.creepersiarena.api.game.GameSession;
import top.ourisland.creepersiarena.api.game.mode.GameRuntime;
import top.ourisland.creepersiarena.api.game.mode.IModePlayerFlow;
import top.ourisland.creepersiarena.api.game.player.PlayerSession;
import top.ourisland.creepersiarena.api.game.player.PlayerSessionStore;
import top.ourisland.creepersiarena.api.game.team.TeamId;
import top.ourisland.creepersiarena.api.job.JobId;
import top.ourisland.creepersiarena.core.config.model.GlobalConfig;
import top.ourisland.creepersiarena.core.game.lobby.LobbyService;
import top.ourisland.creepersiarena.core.game.lobby.item.LobbyItemService;

import java.util.Objects;
import java.util.function.Supplier;
import org.jspecify.annotations.NonNull;

/**
 * Package-private facade for internal player transitions.
 *
 * <p>IMPORTANT: Do NOT register this as a service. External callers must go through
 * {@link GameFlow}.</p>
 */
final class PlayerTransitions {

    private final PlayerSessionFacade sessions;
    private final PlayerStageTransitions stage;
    private final PlayerLobbyTransitions lobby;

    PlayerTransitions(
            @NonNull Plugin plugin,
            @NonNull Logger log,
            @NonNull PlayerSessionStore store,
            @NonNull LobbyItemService lobbyItemService,
            @NonNull LobbyService lobbyService,
            @NonNull Supplier<GlobalConfig> cfg,
            @NonNull Supplier<GameRuntime> runtime,
            @NonNull Supplier<IModePlayerFlow> playerFlow
    ) {
        Objects.requireNonNull(plugin, "plugin is marked non-null but is null");
        Objects.requireNonNull(log, "log is marked non-null but is null");
        Objects.requireNonNull(store, "store is marked non-null but is null");
        Objects.requireNonNull(lobbyItemService, "lobbyItemService is marked non-null but is null");
        Objects.requireNonNull(lobbyService, "lobbyService is marked non-null but is null");
        Objects.requireNonNull(cfg, "cfg is marked non-null but is null");
        Objects.requireNonNull(runtime, "runtime is marked non-null but is null");
        Objects.requireNonNull(playerFlow, "playerFlow is marked non-null but is null");
        this.sessions = new PlayerSessionFacade(plugin, log, store, lobbyItemService);
        var lobbyHooks = new PlayerModeLobbyHooks(log, runtime, playerFlow);
        this.stage = new PlayerStageTransitions(
                log,
                sessions,
                lobbyItemService,
                lobbyService,
                cfg,
                lobbyHooks
        );
        this.lobby = new PlayerLobbyTransitions(log, sessions, lobbyItemService, cfg, lobbyHooks);
    }

    PlayerSession getSession(Player p) {
        return sessions.get(p);
    }

    PlayerSession ensureSession(Player p) {
        return sessions.ensureSession(p);
    }

    Location hubAnchor() {
        return stage.hubAnchor();
    }

    Location deathAnchor() {
        return stage.deathAnchor();
    }

    Location gameSpawn(
            GameSession g,
            GameRuntime runtime,
            IModePlayerFlow playerFlow,
            Player p
    ) {
        return stage.gameSpawn(g, runtime, playerFlow, p);
    }

    void toHub(Player p) {
        stage.toHub(p);
    }

    void toRespawnLobby(Player p, int seconds) {
        stage.toRespawnLobby(p, seconds);
    }

    void toSpectate(Player p, Location where) {
        stage.toSpectate(p, where);
    }

    void toSpectate(Player p) {
        stage.toSpectate(p);
    }

    void enterGame(
            Player p,
            GameSession g,
            GameRuntime runtime,
            IModePlayerFlow playerFlow
    ) {
        stage.enterGame(p, g, runtime, playerFlow);
    }

    void refreshLobbyKit(Player p) {
        lobby.refreshLobbyKit(p);
    }

    boolean acceptsLobbyUiInput(Player p) {
        return lobby.acceptsLobbyUiInput(p);
    }

    boolean allowJobSelection(Player p) {
        return lobby.allowJobSelection(p);
    }

    void selectJob(Player p, JobId jobId) {
        lobby.selectJob(p, jobId);
    }

    void nextJobPage(Player p) {
        lobby.nextJobPage(p);
    }

    void cycleTeam(Player p) {
        lobby.cycleTeam(p);
    }

    boolean selectTeam(Player p, TeamId teamId) {
        return lobby.selectTeam(p, teamId);
    }

    void removeSession(Player p) {
        sessions.remove(p);
    }

}
