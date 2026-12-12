package top.ourisland.creepersiarena;

import org.bukkit.plugin.java.JavaPlugin;
import top.ourisland.creepersiarena.core.bootstrap.PluginBootstrap;
import top.ourisland.creepersiarena.core.bootstrap.StagePhase;
import top.ourisland.creepersiarena.paper.adapter.PaperEventBridge;
import top.ourisland.creepersiarena.paper.adapter.PaperScheduler;
import top.ourisland.creepersiarena.paper.api.PaperTasks;

/**
 * The main class of the plugin.
 *
 * @author Our-Island
 */
public final class CreepersIArena extends JavaPlugin implements PaperTasks.Provider {

    private final PluginBootstrap bootstrap = new PluginBootstrap();
    private PaperScheduler scheduler;

    @Override
    public PaperTasks tasks() {
        return scheduler;
    }

    /**
     * Call to disable or called when disabling the plugin.
     *
     * @see PluginBootstrap#disable()
     */
    @Override
    public void onDisable() {
        try {
            bootstrap.disable();
        } finally {
            if (scheduler != null) scheduler.close();
        }
    }

    /**
     * Call to enable or called when enabling the plugin.
     *
     * @see PluginBootstrap#enable(JavaPlugin)
     */
    @Override
    public void onEnable() {
        scheduler = new PaperScheduler(this);
        PaperEventBridge.register(this, scheduler);
        getServer().getOnlinePlayers().forEach(scheduler::bind);
        bootstrap.enable(this);
    }

    /**
     * Call to hot-reload the plugin. This will NOT disable the plugin first then enable it again.
     *
     * @see PluginBootstrap#reload()
     * @see StagePhase#RELOAD
     */
    public void onReload() {
        bootstrap.reload();
    }

}
