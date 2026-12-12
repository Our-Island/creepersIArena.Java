package top.ourisland.creepersiarena.paper.adapter

import top.ourisland.creepersiarena.paper.api.Task
import top.ourisland.creepersiarena.paper.api.TaskResult
import java.util.concurrent.CompletableFuture
import java.util.concurrent.CompletionStage
import java.util.concurrent.atomic.AtomicBoolean

internal class PaperTask(
    private val repeating: Boolean = false,
    private val retired: Runnable? = null,
) : Task {

    private val result = CompletableFuture<TaskResult>()
    private val claimed = AtomicBoolean()

    override fun completion(): CompletionStage<TaskResult> =
        result.minimalCompletionStage()

    fun bind(cancel: () -> Unit) {
        result.whenComplete { outcome, _ ->
            if (outcome != TaskResult.COMPLETED) cancel()
        }
    }

    fun run(action: Runnable) {
        if (result.isDone || !claimed.compareAndSet(false, true))
            return

        try {
            if (!result.isDone)
                action.run()
            if (!repeating)
                result.complete(TaskResult.COMPLETED)
        } catch (error: Throwable) {
            fail(error)
        } finally {
            if (repeating) claimed.set(false)
        }
    }

    fun fail(error: Throwable) {
        result.completeExceptionally(error)
    }

    fun reject() {
        result.complete(TaskResult.REJECTED)
    }

    fun retire() {
        if (result.complete(TaskResult.RETIRED))
            retired?.run()
    }

    override fun close() {
        if (repeating || claimed.compareAndSet(false, true))
            result.complete(TaskResult.CANCELLED)
    }

}
