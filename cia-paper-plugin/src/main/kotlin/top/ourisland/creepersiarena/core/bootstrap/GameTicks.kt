package top.ourisland.creepersiarena.core.bootstrap

import org.slf4j.Logger
import top.ourisland.creepersiarena.core.game.death.DamageAttributionStore
import top.ourisland.creepersiarena.core.game.mutation.MutationService
import top.ourisland.creepersiarena.extension.runtime.ExtensionRuntime
import top.ourisland.creepersiarena.game.api.GameSessionId
import top.ourisland.creepersiarena.game.api.Outcome
import top.ourisland.creepersiarena.game.runtime.LogicalClock
import java.util.concurrent.atomic.AtomicLong
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

internal class GameTicks(
    private val runtime: ExtensionRuntime,
    private val scope: CoroutineScope,
    private val log: Logger,
    private val mutations: MutationService,
    private val attributions: DamageAttributionStore,
    private val ready: () -> Boolean,
) : AutoCloseable {

    private val clock = LogicalClock(log)
    private var batch: SessionSteps? = null

    fun tick() {
        if (!ready()) return
        try {
            val session = runtime.sessions.active()?.context?.session
            if (batch?.session != session) {
                batch = session?.let { SessionSteps(it, ready, log, runtime, scope) }
            }
            val limit = mutations.maxLogicalStepsPerRun()
            var steps = 0
            clock.pulse(mutations.gameSecondScale(), limit) {
                attributions.tick(attributions.currentTick() + 20)
                steps++
            }
            batch?.advance(steps, limit)
        } catch (failure: Exception) {
            log.warn("[GameTick] error: {}", failure.message, failure)
        }
    }

    override fun close() = clock.close()

    private class SessionSteps(
        val session: GameSessionId,
        private val ready: () -> Boolean,
        private val log: Logger,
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
                    if (!ready()) return@launch
                    val receipt = runtime.step(session) ?: return@launch
                    if (receipt.outcome == Outcome.BUSY) {
                        log.warn("Clock for {} has {} pending steps", session, outstanding.get())
                        return@launch
                    }
                    outstanding.decrementAndGet()
                    when (receipt.outcome) {
                        Outcome.ACCEPTED -> Unit
                        Outcome.STALE, Outcome.CLOSED -> {
                            log.debug("Clock step for {} returned {}", session, receipt)
                            return@launch
                        }

                        else -> log.warn("Clock step for {} returned {}", session, receipt)
                    }
                }
            }
        }

    }

}
