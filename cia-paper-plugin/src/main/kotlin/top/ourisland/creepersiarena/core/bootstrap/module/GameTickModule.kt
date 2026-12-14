package top.ourisland.creepersiarena.core.bootstrap.module

import top.ourisland.creepersiarena.core.bootstrap.BootstrapRuntime
import top.ourisland.creepersiarena.core.bootstrap.IBootstrapModule
import top.ourisland.creepersiarena.core.bootstrap.StageTask
import top.ourisland.creepersiarena.core.bootstrap.annotation.CiaBootstrapModule
import top.ourisland.creepersiarena.core.game.death.DamageAttributionStore
import top.ourisland.creepersiarena.core.game.mutation.MutationService
import top.ourisland.creepersiarena.extension.runtime.ExtensionRuntime
import top.ourisland.creepersiarena.game.api.GameClock
import top.ourisland.creepersiarena.game.api.GameSessionId
import top.ourisland.creepersiarena.game.api.Outcome
import top.ourisland.creepersiarena.game.runtime.LogicalClock
import top.ourisland.creepersiarena.paper.api.PaperTasks
import java.util.concurrent.atomic.AtomicLong
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

@CiaBootstrapModule(name = "game_tick", order = 1300)
class GameTickModule : IBootstrapModule {

    private var activeClock: LogicalClock? = null

    override fun name() =
        "game-tick"

    override fun start(rt: BootstrapRuntime): StageTask =
        StageTask.of(
            {
                val runtime = rt.requireService(ExtensionRuntime::class.java)
                val scope = rt.requireService(CoroutineScope::class.java)
                val clock = LogicalClock(rt.log)
                activeClock = clock
                rt.putService(GameClock::class.java, clock)

                var batch: SessionSteps? = null
                PaperTasks.of(rt.plugin).repeatTicks(20, 20) {
                    if (!rt.ready) return@repeatTicks
                    try {
                        val mutation = rt.getService(MutationService::class.java)
                        val scale = mutation?.gameSecondScale() ?: 1.0
                        val limit = mutation?.maxLogicalStepsPerRun() ?: 1
                        val session = runtime.sessions.active()?.context?.session
                        if (batch?.session != session) {
                            batch = session?.let { SessionSteps(it, rt, runtime, scope) }
                        }

                        var steps = 0
                        clock.pulse(scale, limit) {
                            rt.tickDeathRuntime()
                            steps++
                        }
                        batch?.advance(steps, limit)
                    } catch (error: Exception) {
                        rt.log.warn("[GameTick] error: {}", error.message, error)
                    }
                }.also(rt::trackTask)
            },
            "Starting game tick...",
            "Finished scheduling game tick."
        )

    override fun stop(rt: BootstrapRuntime): StageTask = StageTask.of(
        {
            activeClock?.close()
            activeClock = null
        },
        "Stopping game tick...",
        "Game clock stopped."
    )

    private class SessionSteps(
        val session: GameSessionId,
        private val rt: BootstrapRuntime,
        private val runtime: ExtensionRuntime,
        private val scope: CoroutineScope,
    ) {

        private val outstanding = AtomicLong()
        private var worker: Job? = null

        fun advance(steps: Int, limit: Int) {
            val pending = outstanding.addAndGet(steps.toLong())
            if (pending == 0L || worker?.isCompleted == false) return
            val count = minOf(pending, limit.coerceAtLeast(1).toLong()).toInt()
            worker = scope.launch(start = CoroutineStart.UNDISPATCHED) {
                repeat(count) {
                    if (!rt.ready) return@launch
                    val receipt = runtime.step(session) ?: return@launch
                    if (receipt.outcome == Outcome.BUSY) {
                        rt.log.warn("Clock for {} has {} pending steps", session, outstanding.get())
                        return@launch
                    }
                    outstanding.decrementAndGet()
                    when (receipt.outcome) {
                        Outcome.ACCEPTED -> Unit
                        Outcome.STALE, Outcome.CLOSED -> {
                            rt.log.debug("Clock step for {} returned {}", session, receipt)
                            return@launch
                        }

                        else -> rt.log.warn("Clock step for {} returned {}", session, receipt)
                    }
                }
            }
        }

    }

    private fun BootstrapRuntime.tickDeathRuntime() {
        val attributions = getService(DamageAttributionStore::class.java) ?: return
        val current = attributions.currentTick() + 20

        attributions.tick(current)
    }

}
