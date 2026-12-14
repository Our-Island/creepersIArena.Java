package top.ourisland.creepersiarena.game.runtime

import top.ourisland.creepersiarena.game.api.player.Connection
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.launch

internal class EffectQueue {

    private val available = MutableStateFlow(CAPACITY)
    private val tails = mutableMapOf<Connection, Job>()
    private var barrier: Job? = null

    fun hasRoom(count: Int) =
        count <= available.value

    suspend fun awaitRoom(count: Int) {
        available.first { it >= count }
    }

    fun schedule(
        scope: CoroutineScope,
        target: Connection?,
        action: suspend () -> Unit,
    ) {
        tails.values.removeIf { it.isCompleted }
        val dependencies = when (target) {
            null -> tails.values.toList().ifEmpty { listOfNotNull(barrier) }
            else -> listOfNotNull(tails[target] ?: barrier)
        }

        check(hasRoom(1)) { "Effect queue capacity exceeded" }
        available.update { it - 1 }
        val job = scope.launch {
            dependencies.joinAll()
            action()
        }
        job.invokeOnCompletion { available.update { it + 1 } }

        if (target == null) {
            tails.clear()
            barrier = job
        } else {
            tails[target] = job
        }
    }

    companion object {

        const val CAPACITY = 1024

    }

}
