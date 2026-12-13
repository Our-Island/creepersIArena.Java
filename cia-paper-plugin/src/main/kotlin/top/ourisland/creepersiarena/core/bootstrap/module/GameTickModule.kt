package top.ourisland.creepersiarena.core.bootstrap.module

import top.ourisland.creepersiarena.core.bootstrap.BootstrapRuntime
import top.ourisland.creepersiarena.core.bootstrap.IBootstrapModule
import top.ourisland.creepersiarena.core.bootstrap.StageTask
import top.ourisland.creepersiarena.core.bootstrap.annotation.CiaBootstrapModule
import top.ourisland.creepersiarena.core.game.GameLifecycle
import top.ourisland.creepersiarena.core.game.death.DamageAttributionStore
import top.ourisland.creepersiarena.core.game.death.DeathStreakService
import top.ourisland.creepersiarena.core.game.mutation.MutationService
import top.ourisland.creepersiarena.game.api.GameClock
import top.ourisland.creepersiarena.game.runtime.LogicalClock
import top.ourisland.creepersiarena.paper.api.PaperTasks
import top.ourisland.creepersiarena.paper.api.Task

@CiaBootstrapModule(name = "game_tick", order = 1300)
class GameTickModule : IBootstrapModule {

    private var pulse: Task? = null
    private var activeClock: LogicalClock? = null

    override fun name() =
        "game-tick"

    override fun start(rt: BootstrapRuntime): StageTask =
        StageTask.of(
            {
                val flow = rt.requireService(GameLifecycle::class.java)
                val clock = LogicalClock(rt.log())
                activeClock = clock
                rt.putService(GameClock::class.java, clock)

                pulse = PaperTasks.of(rt.plugin())
                        .repeatTicks(20, 20) {
                            try {
                                val mutation = rt.getService(MutationService::class.java)
                                val scale = mutation?.gameSecondScale() ?: 1.0
                                val limit = mutation?.maxLogicalStepsPerRun() ?: 1

                                clock.pulse(scale, limit) {
                                    flow.tick1s()
                                    rt.tickDeathRuntime()
                                }
                            } catch (error: Throwable) {
                                rt.log().warn("[GameTick] error: {}", error.message, error)
                            }
                        }.also(rt::trackTask)
            },
            "Starting game tick...",
            "Finished scheduling game tick."
        )

    override fun stop(rt: BootstrapRuntime): StageTask = StageTask.of(
        {
            pulse?.close()
            activeClock?.close()
            activeClock = null
            pulse = null
        },
        "Stopping game tick...",
        "Finished scheduling game tick."
    )

    private fun BootstrapRuntime.tickDeathRuntime() {
        val attributions = getService(DamageAttributionStore::class.java) ?: return
        val streaks = getService(DeathStreakService::class.java) ?: return
        val current = attributions.currentTick() + 20

        attributions.tick(current)
        streaks.tick(current)
    }

}
