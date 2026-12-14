package top.ourisland.creepersiarena;

import org.bukkit.plugin.java.JavaPlugin;
import top.ourisland.creepersiarena.core.bootstrap.PluginBootstrap;
import top.ourisland.creepersiarena.core.bootstrap.StagePhase;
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
        bootstrap.disable();
        scheduler = null;
    }

    /**
     * Call to enable or called when enabling the plugin.
     *
     * @see PluginBootstrap#enable(JavaPlugin, PaperScheduler)
     */
    @Override
    public void onEnable() {
        scheduler = new PaperScheduler(this);
        bootstrap.enable(this, scheduler);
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
