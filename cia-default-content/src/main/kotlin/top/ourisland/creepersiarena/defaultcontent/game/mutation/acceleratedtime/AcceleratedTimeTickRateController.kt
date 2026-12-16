package top.ourisland.creepersiarena.defaultcontent.game.mutation.acceleratedtime

import org.bukkit.Bukkit
import org.slf4j.Logger
import java.util.*

internal class AcceleratedTimeTickRateController(private val logger: Logger) {

    private var applied = false

    fun applyTickRate(rate: Double): Boolean {
        val formatted = String.format(
            Locale.ROOT,
            "%.3f",
            maxOf(20.0, rate)
        )
        try {
            val ok = Bukkit.dispatchCommand(
                Bukkit.getConsoleSender(),
                "tick rate $formatted"
            )
            applied = ok
            if (ok) {
                logger.info(
                    "[Mutation] Applied accelerated-time vanilla tick rate {}.",
                    formatted,
                )
            } else {
                logger.warn(
                    "[Mutation] Bukkit refused accelerated-time tick rate {}.",
                    formatted,
                )
            }
            return ok
        } catch (t: Throwable) {
            applied = false
            logger.warn(
                "[Mutation] Failed to apply accelerated-time vanilla tick rate {}: {}",
                formatted,
                t.message,
            )
            return false
        }
    }

    fun resetToNormal() {
        if (!applied) return
        try {
            Bukkit.dispatchCommand(Bukkit.getConsoleSender(), "tick rate 20")
            logger.info(
                "[Mutation] Reset accelerated-time vanilla tick rate to 20.",
            )
        } catch (t: Throwable) {
            logger.warn(
                "[Mutation] Failed to reset accelerated-time vanilla tick rate: {}",
                t.message,
                t,
            )
        } finally {
            applied = false
        }
    }

}
