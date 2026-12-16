package top.ourisland.creepersiarena.defaultcontent.game.mutation.acceleratedtime

import org.bukkit.GameRules
import org.bukkit.World
import org.slf4j.Logger

internal class AcceleratedTimeWorldController(private val logger: Logger) {

    fun onStart(world: World?, config: AcceleratedTimeMutationConfig) {
        if (world == null || !config.startDaylightCycle) return
        try {
            world.setGameRule(GameRules.ADVANCE_TIME, true)
        } catch (t: Throwable) {
            logger.warn(
                "[Mutation] Failed to enable accelerated-time daylight cycle: {}",
                t.message,
                t,
            )
        }
    }

    fun tick(
        world: World?,
        config: AcceleratedTimeMutationConfig,
        targetCount: Int,
        syntheticSteps: Int,
    ) {
        if (world == null
            || config.timeAddPerTargetPerTick <= 0L
            || targetCount <= 0
            || syntheticSteps <= 0
        ) return
        try {
            val delta = config.timeAddPerTargetPerTick * targetCount * syntheticSteps.toLong()
            world.fullTime += delta
        } catch (t: Throwable) {
            logger.warn(
                "[Mutation] Failed to advance accelerated-time world time: {}",
                t.message,
                t,
            )
        }
    }

    fun onReset(world: World?, config: AcceleratedTimeMutationConfig) {
        if (world == null) return
        try {
            world.setGameRule(GameRules.ADVANCE_TIME, config.resetDaylightCycle)
            if (config.resetTimeEnabled) {
                world.time = config.resetTime
            }
        } catch (t: Throwable) {
            logger.warn(
                "[Mutation] Failed to reset accelerated-time world time: {}",
                t.message,
                t,
            )
        }
    }

}
