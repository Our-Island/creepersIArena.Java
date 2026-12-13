package top.ourisland.creepersiarena.core.bootstrap;

import org.bukkit.plugin.java.JavaPlugin;
import org.slf4j.Logger;
import top.ourisland.creepersiarena.paper.api.Task;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Runtime context shared across bootstrap stages.
 *
 * <p>This class provides:
 * <ul>
 *   <li>Access to the owning {@link JavaPlugin} and its {@link Logger}.</li>
 *   <li>A lightweight {@link ServiceRegistry} for cross-module dependency sharing.</li>
 *   <li>Tracking and bulk cancellation of scheduled {@link Task}s created during bootstrap.</li>
 * </ul>
 *
 * <h2>Thread-safety</h2>
 * <p>This class is <b>not</b> thread-safe. It is intended to be used on the Bukkit main thread
 * during plugin enable/disable/reload flows.</p>
 */
public final class BootstrapRuntime {

    private final JavaPlugin plugin;
    private final Logger log;
    private final Runnable reloadAction;
    private final ServiceRegistry services = new ServiceRegistry();

    private final List<Task> tasks = new ArrayList<>();

    /**
     * Creates a runtime bound to the given plugin.
     *
     * @param plugin the plugin instance (must not be null)
     */
    public BootstrapRuntime(JavaPlugin plugin) {
        this(plugin, null);
    }

    /**
     * Creates a runtime bound to the given plugin.
     *
     * @param plugin       the plugin instance (must not be null)
     * @param reloadAction action used by core code to request a plugin reload; may be null
     */
    public BootstrapRuntime(JavaPlugin plugin, Runnable reloadAction) {
        this.plugin = plugin;
        this.log = plugin.getSLF4JLogger();
        this.reloadAction = reloadAction == null
                ? () -> {
        }
                : reloadAction;
    }

    /**
     * Requests a plugin reload without depending on the concrete Paper plugin entrypoint class.
     */
    public void reloadPlugin() {
        reloadAction.run();
    }

    /**
     * Retrieves a required service from the registry.
     *
     * @param type service class key
     *
     * @return the registered instance
     */
    public <T> T requireService(Class<T> type) {
        return services.require(type);
    }

    /**
     * Retrieves an optional service from the registry.
     *
     * @param type service class key
     *
     * @return the registered instance, or {@code null} if not present
     */
    public <T> T getService(Class<T> type) {
        return services.get(type);
    }

    /**
     * Registers (or replaces) a service in the registry.
     *
     * @param type  service class key
     * @param value service instance (may be null, but strongly discouraged)
     */
    public <T> void putService(Class<T> type, T value) {
        services.put(type, value);
    }

    /**
     * Bulk registers services into the registry.
     *
     * <p>Primarily useful when integrating modules that provide a map of services.
     * Existing entries may be overwritten.</p>
     *
     * @param providedServices map of service class to instance; if null, this method is a no-op
     */
    @SuppressWarnings({"unchecked", "rawtypes"})
    public void putAllServices(Map<Class<?>, Object> providedServices) {
        if (providedServices == null) {
            return;
        }

        providedServices.forEach(
                (clazz, instance) -> this.services.put((Class) clazz, instance)
        );
    }

    /**
     * Tracks a Paper Task so it can be cancelled later (typically on disable).
     *
     * @param task task to track; null is ignored
     */
    public void trackTask(Task task) {
        if (task != null) {
            tasks.add(task);
        }
    }

    /**
     * Cancels all tracked tasks and clears the tracked list.
     *
     * <p>This method suppresses and ignores cancellation errors to avoid breaking shutdown
     * flows.</p>
     */
    public void cancelTrackedTasks() {
        for (Task task : tasks) {
            try {
                task.close();
            } catch (Throwable _) {
            }
        }
        tasks.clear();
    }

    public JavaPlugin plugin() {
        return plugin;
    }

    public Logger log() {
        return log;
    }

    public Runnable reloadAction() {
        return reloadAction;
    }

    public ServiceRegistry services() {
        return services;
    }

    public List<Task> tasks() {
        return tasks;
    }

}
