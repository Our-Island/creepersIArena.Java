package top.ourisland.creepersiarena.core.bootstrap

import org.bukkit.plugin.Plugin
import top.ourisland.creepersiarena.paper.api.Task
import java.util.concurrent.CompletionStage
import java.util.function.Supplier

class BootstrapRuntime(
    @get:JvmName("plugin") val plugin: Plugin,
    private val reload: Supplier<CompletionStage<Unit>>,
) {

    @get:JvmName("log")
    val log = plugin.slF4JLogger

    private val services = ServiceRegistry()
    private val producers = mutableListOf<Task>()

    @Volatile
    var ready = false
        internal set

    fun reloadPlugin() = reload.get()

    fun <T : Any> requireService(type: Class<T>): T =
        services.require(type)

    fun <T : Any> getService(type: Class<T>): T? =
        services.get(type)

    fun <T : Any> putService(type: Class<T>, value: T) =
        services.put(type, value)

    fun putAllServices(entries: Map<Class<*>, Any>) {
        entries.forEach { (type, value) -> register(type, value) }
    }

    private fun <T> register(type: Class<T>, value: Any) =
        services.put(type, type.cast(value))

    fun trackTask(task: Task) {
        producers += task
    }

    fun cancelTrackedTasks() {
        producers.asReversed().forEach { task ->
            try {
                task.close()
            } catch (failure: Exception) {
                log.error("[Bootstrap] Failed to stop producer {}", task, failure)
            }
        }
        producers.clear()
    }

}
