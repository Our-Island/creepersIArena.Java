package top.ourisland.creepersiarena.core.bootstrap.module;

import top.ourisland.creepersiarena.core.bootstrap.BootstrapRuntime;
import top.ourisland.creepersiarena.core.bootstrap.IBootstrapModule;
import top.ourisland.creepersiarena.core.bootstrap.StageTask;
import top.ourisland.creepersiarena.core.bootstrap.annotation.CiaBootstrapModule;
import top.ourisland.creepersiarena.core.config.ConfigManager;
import top.ourisland.creepersiarena.core.game.GameControl;

/**
 * Module that starts the configured default mode when loading.
 *
 * @author Chiloven945
 */
@CiaBootstrapModule(
        name = "default_start",
        order = 1200
)
public final class DefaultStartModule implements IBootstrapModule {

    @Override
    public String name() {
        return "default-start";
    }

    @Override
    public StageTask start(BootstrapRuntime rt) {
        return StageTask.of(
                () -> {
                    var gameManager = rt.requireService(GameControl.class);
                    var cfg = rt.requireService(ConfigManager.class).globalConfig();
                    var defaultMode = cfg.game().defaultMode();
                    if (defaultMode == null) {
                        rt.log()
                                .info("[Game] No default mode configured; skipping automatic game start.");
                        return;
                    }
                    gameManager.startAuto(defaultMode);
                },
                "Starting configured default mode if possible...",
                "Default mode started or queued."
        );
    }

}
