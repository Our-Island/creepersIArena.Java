package top.ourisland.creepersiarena.kotlin.api

import top.ourisland.creepersiarena.extension.api.ExtensionContext
import top.ourisland.creepersiarena.extension.api.ExtensionTask
import java.util.concurrent.CompletableFuture
import java.util.concurrent.CompletionStage
import kotlinx.coroutines.*

fun ExtensionContext.launchOnEnable(
    dispatcher: CoroutineDispatcher = Dispatchers.Default,
    block: suspend CoroutineScope.() -> Unit
) {
    task(EnableTask(owner().value, dispatcher, block))
}

private class EnableTask(
    name: String,
    dispatcher: CoroutineDispatcher,
    block: suspend CoroutineScope.() -> Unit
) : ExtensionTask {

    private val scope = CoroutineScope(dispatcher + CoroutineName(name))
    private val work = scope.async(start = CoroutineStart.LAZY, block = block)
    private val stopped = CompletableFuture<Void>()

    init {
        work.invokeOnCompletion { cause ->
            scope.cancel()
            if (cause == null || cause is CancellationException) stopped.complete(null)
            else stopped.completeExceptionally(cause)
        }
    }

    override fun start(): CompletionStage<Void> {
        work.start()
        return stopped.minimalCompletionStage()
    }

    override fun cancel() {
        work.cancel()
    }

}
