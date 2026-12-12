package top.ourisland.creepersiarena.game.runtime

import top.ourisland.creepersiarena.game.api.Participation
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.*

internal class EffectQueue {

    private val outstanding = AtomicInteger()
    private val tails = mutableMapOf<Participation, Job>()
    private var barrier: Job? = null

    fun hasRoom(count: Int) =
        count <= 1024 - outstanding.get()

    fun schedule(
        scope: CoroutineScope,
        target: Participation?,
        action: suspend () -> Unit,
    ) {
        tails.values.removeIf { it.isCompleted }
        val dependencies = if (target == null) {
            tails.values.toList().ifEmpty { listOfNotNull(barrier) }
        } else {
            listOfNotNull(tails[target] ?: barrier)
        }

        outstanding.incrementAndGet()
        val job = scope.launch {
            dependencies.joinAll()
            action()
        }
        job.invokeOnCompletion { outstanding.decrementAndGet() }

        if (target == null) {
            tails.clear()
            barrier = job
        } else {
            tails[target] = job
        }
    }

}
