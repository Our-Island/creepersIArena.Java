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
    task(object : ExtensionTask {
        private lateinit var scope: CoroutineScope

        override fun start(): CompletionStage<Void> {
            scope = CoroutineScope(dispatcher + CoroutineName(owner().value))
            val stopped = CompletableFuture<Void>()
            scope.async(block = block).invokeOnCompletion { error ->
                scope.cancel()
                when (error) {
                    null,
                    is CancellationException -> stopped.complete(null)

                    else -> stopped.completeExceptionally(error)
                }
            }
            return stopped.minimalCompletionStage()
        }

        override fun cancel() =
            scope.cancel()
    })
}
