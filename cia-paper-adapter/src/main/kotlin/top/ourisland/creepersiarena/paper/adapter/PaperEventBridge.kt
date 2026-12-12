package top.ourisland.creepersiarena.paper.adapter

import org.bukkit.event.Cancellable
import org.bukkit.event.HandlerList
import org.bukkit.event.Listener
import org.bukkit.plugin.Plugin
import top.ourisland.creepersiarena.game.api.GameSession
import top.ourisland.creepersiarena.game.api.Receipt
import top.ourisland.creepersiarena.paper.api.DecisionPolicy
import top.ourisland.creepersiarena.paper.api.Disposition
import java.util.concurrent.CompletionStage

object PaperEventBridge {

    @JvmStatic
    fun register(plugin: Plugin, listener: Listener) {
        plugin.server.pluginManager.registerEvents(listener, plugin)
    }

    @JvmStatic
    fun unregister(listener: Listener) {
        HandlerList.unregisterAll(listener)
    }

    @JvmStatic
    fun unregisterAll(plugin: Plugin) {
        HandlerList.unregisterAll(plugin)
    }

    @JvmStatic
    fun <F> decide(
        event: Cancellable,
        session: GameSession,
        facts: F,
        policy: DecisionPolicy<F>,
        onCancel: Runnable,
    ): CompletionStage<Receipt>? {
        val decision = policy.decide(session.snapshot(), facts)

        if (decision.disposition == Disposition.CANCEL) {
            event.isCancelled = true
            onCancel.run()
        }

        return decision.command?.let(session::submit)
    }

}
