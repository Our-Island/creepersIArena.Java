package top.ourisland.creepersiarena.core.bootstrap.module;

import org.bukkit.Bukkit;
import top.ourisland.creepersiarena.core.bootstrap.BootstrapRuntime;
import top.ourisland.creepersiarena.core.bootstrap.IBootstrapModule;
import top.ourisland.creepersiarena.core.bootstrap.StageTask;
import top.ourisland.creepersiarena.core.bootstrap.annotation.CiaBootstrapModule;
import top.ourisland.creepersiarena.core.game.flow.PlayerActions;
import top.ourisland.creepersiarena.paper.api.PaperTasks;

/**
 * Module attempting to fix issues occurred when reloading the plugin.
 *
 * @author Chiloven945
 */
@CiaBootstrapModule(
        name = "reload_online_players",
        order = 1400
)
public final class ReloadOnlinePlayersModule implements IBootstrapModule {

    @Override
    public String name() {
        return "reload-online-players";
    }

    @Override
    public StageTask start(BootstrapRuntime rt) {
        return StageTask.of(
                () -> {
                    var flow = rt.requireService(PlayerActions.class);

                    int online = Bukkit.getOnlinePlayers().size();
                    if (online == 0) {
                        return;
                    }

                    rt.log().info("[Player] Initializing {} already-online players.", online);
                    Bukkit.getOnlinePlayers().forEach(player ->
                            PaperTasks.of(rt.plugin()).later(
                                    player, (p, _) -> {
                                        try {
                                            flow.onPlayerJoinServer(p);
                                        } catch (Throwable t) {
                                            rt.log()
                                                    .warn(
                                                            "[Player] Failed to initialize online player: {}",
                                                            p.getName(),
                                                            t
                                                    );
                                        }
                                    }, null, 1L
                            ));
                }, null, null
        );
    }

}
