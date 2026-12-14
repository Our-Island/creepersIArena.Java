package top.ourisland.creepersiarena.core.bootstrap

import org.bukkit.event.Listener
import top.ourisland.creepersiarena.paper.adapter.PaperEventBridge
import java.util.function.Supplier

class ListenerBinder(@get:JvmName("rt") val rt: BootstrapRuntime) {

    var registeredCount = 0
        private set

    fun register(name: String, factory: Supplier<out Listener>) {
        try {
            PaperEventBridge.register(rt.plugin, factory.get())
            registeredCount++
        } catch (failure: Exception) {
            throw IllegalStateException("Failed to register listener $name", failure)
        }
    }

}
