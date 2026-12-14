package top.ourisland.creepersiarena.core.bootstrap.module;

import top.ourisland.creepersiarena.core.bootstrap.BootstrapRuntime;
import top.ourisland.creepersiarena.core.bootstrap.IBootstrapModule;
import top.ourisland.creepersiarena.core.bootstrap.ListenerBinder;
import top.ourisland.creepersiarena.core.bootstrap.StageTask;
import top.ourisland.creepersiarena.core.bootstrap.annotation.CiaBootstrapModule;
import top.ourisland.creepersiarena.core.config.ConfigManager;
import top.ourisland.creepersiarena.core.game.SessionRoster;
import top.ourisland.creepersiarena.core.game.lobby.item.LobbyItemCodec;
import top.ourisland.creepersiarena.core.game.lobby.item.LobbyItemFactory;
import top.ourisland.creepersiarena.core.game.lobby.item.LobbyItemService;
import top.ourisland.creepersiarena.core.game.lobby.item.LobbyUiListener;
import top.ourisland.creepersiarena.core.job.JobManager;
import top.ourisland.creepersiarena.paper.api.LobbyKits;

import java.util.Map;

/**
 * Module controlling user interface in lobbies.
 *
 * @author Chiloven945
 */
@CiaBootstrapModule(
        name = "lobby_ui",
        order = 800
)
public final class LobbyUiModule implements IBootstrapModule {

    @Override
    public String name() {
        return "lobby-ui";
    }

    @Override
    public StageTask install(BootstrapRuntime rt) {
        return StageTask.of(
                () -> {
                    var jobManager = rt.requireService(JobManager.class);

                    var lobbyItemCodec = new LobbyItemCodec(rt.plugin());
                    var lobbyItemFactory = new LobbyItemFactory(lobbyItemCodec, jobManager);
                    var lobbyItemService = new LobbyItemService(
                            lobbyItemFactory, jobManager, rt.requireService(ConfigManager.class)
                    );
                    rt.putAllServices(Map.of(
                            LobbyKits.class, lobbyItemService,
                            LobbyItemCodec.class, lobbyItemCodec,
                            LobbyItemFactory.class, lobbyItemFactory,
                            LobbyItemService.class, lobbyItemService
                    ));
                }, "Building lobby UI...", "Finished building lobby UI."
        );
    }

    @Override
    public boolean registerListeners(ListenerBinder binder) {
        var rt = binder.rt();

        binder.register(
                "LobbyUiListener", () -> new LobbyUiListener(
                        rt.requireService(LobbyItemCodec.class),
                        rt.requireService(SessionRoster.class)
                )
        );

        return true;
    }

}
