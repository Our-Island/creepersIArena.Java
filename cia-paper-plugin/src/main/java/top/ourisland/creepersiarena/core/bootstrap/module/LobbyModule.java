package top.ourisland.creepersiarena.core.bootstrap.module;

import org.bukkit.World;
import top.ourisland.creepersiarena.api.game.player.PlayerSessionStore;
import top.ourisland.creepersiarena.core.bootstrap.BootstrapRuntime;
import top.ourisland.creepersiarena.core.bootstrap.IBootstrapModule;
import top.ourisland.creepersiarena.core.bootstrap.ListenerBinder;
import top.ourisland.creepersiarena.core.bootstrap.StageTask;
import top.ourisland.creepersiarena.core.bootstrap.annotation.CiaBootstrapModule;
import top.ourisland.creepersiarena.core.config.ConfigManager;
import top.ourisland.creepersiarena.core.game.flow.PlayerActions;
import top.ourisland.creepersiarena.core.game.flow.PlayerStateRulesListener;
import top.ourisland.creepersiarena.core.game.lobby.LobbyEntryListener;
import top.ourisland.creepersiarena.core.game.lobby.LobbyManager;
import top.ourisland.creepersiarena.core.game.lobby.LobbyService;

import java.util.Map;

/**
 * Module controlling lobbies (hub, death).
 *
 * @author Chiloven945
 */
@CiaBootstrapModule(
        name = "lobby",
        order = 400
)
public final class LobbyModule implements IBootstrapModule {

    @Override
    public String name() {
        return "lobby";
    }

    @Override
    public StageTask install(BootstrapRuntime rt) {
        return StageTask.of(
                () -> {
                    var log = rt.log();

                    var world = rt.requireService(World.class);
                    var cfg = rt.requireService(ConfigManager.class);

                    var lobbyManager = new LobbyManager(world, log);
                    lobbyManager.reload(cfg.globalConfig());

                    var lobbyService = new LobbyService(lobbyManager);

                    rt.putAllServices(Map.of(
                            LobbyManager.class, lobbyManager,
                            LobbyService.class, lobbyService
                    ));
                }, "Loading lobbies...", "Finished loading lobbies."
        );
    }

    @Override
    public StageTask reload(BootstrapRuntime rt) {
        return StageTask.of(
                () -> {
                    var cfg = rt.requireService(ConfigManager.class);
                    var lobbyManager = rt.requireService(LobbyManager.class);

                    lobbyManager.reload(cfg.globalConfig());
                }, "Reloading lobbies...", "Lobbies reloaded."
        );
    }

    @Override
    public boolean registerListeners(ListenerBinder binder) {
        var rt = binder.rt();

        binder.register(
                "LobbyEntryListener", () -> new LobbyEntryListener(
                        rt.plugin(),
                        rt.log(),
                        rt.requireService(LobbyService.class),
                        rt.requireService(PlayerSessionStore.class),
                        rt.requireService(PlayerActions.class)
                )
        );

        binder.register(
                "PlayerStateRulesListener", () -> new PlayerStateRulesListener(
                        rt.requireService(PlayerSessionStore.class),
                        rt.requireService(LobbyService.class),
                        rt.requireService(ConfigManager.class)
                )
        );

        return true;
    }

}
