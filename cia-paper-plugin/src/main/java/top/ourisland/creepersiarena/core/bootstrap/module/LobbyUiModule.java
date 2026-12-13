package top.ourisland.creepersiarena.core.bootstrap.module;

import org.bukkit.entity.Player;
import top.ourisland.creepersiarena.api.game.player.PlayerSession;
import top.ourisland.creepersiarena.api.game.player.PlayerSessionStore;
import top.ourisland.creepersiarena.api.game.team.TeamId;
import top.ourisland.creepersiarena.core.bootstrap.BootstrapRuntime;
import top.ourisland.creepersiarena.core.bootstrap.IBootstrapModule;
import top.ourisland.creepersiarena.core.bootstrap.ListenerBinder;
import top.ourisland.creepersiarena.core.bootstrap.StageTask;
import top.ourisland.creepersiarena.core.bootstrap.annotation.CiaBootstrapModule;
import top.ourisland.creepersiarena.core.config.ConfigManager;
import top.ourisland.creepersiarena.core.game.flow.PlayerActions;
import top.ourisland.creepersiarena.core.game.lobby.item.LobbyItemCodec;
import top.ourisland.creepersiarena.core.game.lobby.item.LobbyItemFactory;
import top.ourisland.creepersiarena.core.game.lobby.item.LobbyItemService;
import top.ourisland.creepersiarena.core.game.lobby.item.LobbyUiListener;
import top.ourisland.creepersiarena.core.job.JobManager;
import top.ourisland.creepersiarena.paper.api.LobbyKits;

import java.util.List;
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
                    var lobbyItemService = new LobbyItemService(lobbyItemFactory, jobManager);

                    var config = rt.requireService(ConfigManager.class);
                    rt.putService(
                            LobbyKits.class, new LobbyKits() {
                                @Override
                                public void applyHubKit(
                                        Player player,
                                        PlayerSession session,
                                        List<TeamId> teams,
                                        boolean showJobs
                                ) {
                                    lobbyItemService.applyHubKit(
                                            player,
                                            session,
                                            config.globalConfig(),
                                            teams,
                                            showJobs
                                    );
                                }

                                @Override
                                public void applyJobSelectionKit(
                                        Player player,
                                        PlayerSession session
                                ) {
                                    lobbyItemService.applyJobSelectionKit(
                                            player,
                                            session,
                                            config.globalConfig()
                                    );
                                }
                            }
                    );
                    rt.putAllServices(Map.of(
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
                        rt.requireService(PlayerSessionStore.class),
                        rt.requireService(PlayerActions.class)
                )
        );

        return true;
    }

}
