package top.ourisland.creepersiarena.core.bootstrap;

import org.bukkit.plugin.java.JavaPlugin;
import top.ourisland.creepersiarena.core.bootstrap.discovery.AnnotationComponentScanner;
import top.ourisland.creepersiarena.core.bootstrap.discovery.ComponentCatalog;
import top.ourisland.creepersiarena.core.bootstrap.discovery.ModuleOrderResolver;
import top.ourisland.creepersiarena.core.extension.loading.BundledExtensionExtractor;
import top.ourisland.creepersiarena.core.extension.loading.CiaExtensionManager;
import top.ourisland.creepersiarena.core.extension.loading.CiaExtensionRuntimeContext;
import top.ourisland.creepersiarena.core.identity.NamespaceRegistry;
import top.ourisland.creepersiarena.paper.adapter.PaperEventBridge;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.IntStream;
import org.jspecify.annotations.NonNull;

/**
 * Main plugin bootstrap class.
 *
 * @author Chiloven945
 */
public final class PluginBootstrap {

    private final List<IBootstrapModule> bootstrapModules = new ArrayList<>();
    private BootstrapRuntime rt;

    /**
     * Method should be called on plugin {@code onEnable()} method.
     *
     * @param plugin the {@link JavaPlugin} instance.
     */
    public void enable(JavaPlugin plugin) {
        this.rt = new BootstrapRuntime(plugin, this::reload);

        var namespaces = new NamespaceRegistry();
        rt.putService(NamespaceRegistry.class, namespaces);
        var catalog = new ComponentCatalog(namespaces);
        new AnnotationComponentScanner().scanInto(
                plugin,
                plugin.getClass().getPackageName(),
                catalog
        );
        rt.putService(ComponentCatalog.class, catalog);

        new BundledExtensionExtractor(plugin, rt.log()).extractAll();

        var data = plugin.getDataFolder().toPath();
        var extensionManager = new CiaExtensionManager(
                data.resolve("extensions"),
                data.resolve("extension-data"),
                plugin.getClass().getClassLoader(),
                rt.log(),
                plugin.getPluginMeta().getVersion(),
                namespaces,
                CiaExtensionRuntimeContext.factory(rt, catalog)
        );
        rt.putService(CiaExtensionManager.class, extensionManager);
        extensionManager.loadAll();

        bootstrapModules.clear();
        bootstrapModules.addAll(new ModuleOrderResolver().sort(catalog.modules()));

        var log = rt.log();
        long t0 = System.nanoTime();

        int total = bootstrapModules.size();
        log.info("[Bootstrap] Installing {} modules...", total);

        IntStream.range(0, total)
                .forEach(i -> runStage(
                        StagePhase.LOAD,
                        i + 1,
                        total,
                        bootstrapModules.get(i)
                ));

        extensionManager.enableAll();

        var binder = new ListenerBinder(rt).verbose(false);
        int usedModules = 0;
        for (IBootstrapModule m : bootstrapModules) {
            try {
                if (m.registerListeners(binder)) {
                    usedModules++;
                }
            } catch (Throwable t) {
                log.warn("[Bootstrap-Listener] [{}] failed: {}", m.name(), t.getMessage(), t);
            }
        }
        log.info(
                "[Bootstrap-Listener] done (modules={} listeners={})",
                usedModules,
                binder.registeredCount()
        );

        log.info("[Bootstrap] Starting {} modules...", total);
        IntStream.range(0, total)
                .forEach(i -> runStage(
                        StagePhase.START,
                        i + 1,
                        total,
                        bootstrapModules.get(i)
                ));

        long ms = (System.nanoTime() - t0) / 1_000_000L;
        log.info("[Bootstrap] Enabled in {}ms.", ms);
        log.info("creepersIArena is enabled!");
    }

    /**
     * Plugin hot-reload method. Call to hot-reload the plugin.
     */
    public void reload() {
        if (rt == null) {
            return;
        }

        var log = rt.log();
        long t0 = System.nanoTime();

        int total = bootstrapModules.size();
        log.info("[Bootstrap] Reloading {} modules...", total);

        IntStream.range(0, total)
                .forEach(i -> runStage(
                        StagePhase.RELOAD,
                        i + 1,
                        total,
                        bootstrapModules.get(i)
                ));

        long ms = (System.nanoTime() - t0) / 1_000_000L;
        log.info("[Bootstrap] Reloaded in {}ms.", ms);
    }

    /**
     * Method should be called on plugin {@code onDisable()} method.
     */
    public void disable() {
        if (rt == null) {
            return;
        }

        var log = rt.log();
        long t0 = System.nanoTime();

        var extensionManager = rt.getService(CiaExtensionManager.class);
        if (extensionManager != null) {
            extensionManager.disableAll();
        }

        try {
            PaperEventBridge.unregisterAll(rt.plugin());
        } catch (Throwable t) {
            log.warn("[Bootstrap] Unregister listeners failed: {}", t.getMessage(), t);
        }

        int total = bootstrapModules.size();
        for (int i = total - 1; i >= 0; i--) {
            runStage(StagePhase.STOP, i + 1, total, bootstrapModules.get(i));
        }

        rt.cancelTrackedTasks();

        long ms = (System.nanoTime() - t0) / 1_000_000L;
        log.info("[Bootstrap] Disabled in {}ms.", ms);
        log.info("creepersIArena is disabled!");
        rt = null;
    }

    /**
     * Universal stage running method.
     *
     * @param phase the phase to be run
     * @param idx   the number of the module
     * @param total the total number of modules
     * @param m     the module to be executed
     */
    private void runStage(
            @NonNull StagePhase phase,
            int idx,
            int total,
            @NonNull IBootstrapModule m
    ) {
        String logPrefix = String.format("[%s] (%d/%d) [%s]", phase.tag(), idx, total, m.name());

        try {
            var task = switch (phase) {
                case LOAD -> m.install(rt);
                case START -> m.start(rt);
                case STOP -> m.stop(rt);
                case RELOAD -> m.reload(rt);
            };

            if (task == null) {
                return;
            }

            logIfPresent(logPrefix, task.beginMessage());
            task.action().run();
            logIfPresent(logPrefix, task.endMessage());

        } catch (Throwable t) {
            rt.log().error("{} failed: {}", logPrefix, t.getMessage(), t);
            throw t;
        }
    }

    private void logIfPresent(String prefix, String message) {
        if (message != null && !message.isBlank()) {
            rt.log().info("{} {}", prefix, message);
        }
    }

    public List<IBootstrapModule> bootstrapModules() {
        return bootstrapModules;
    }

}
