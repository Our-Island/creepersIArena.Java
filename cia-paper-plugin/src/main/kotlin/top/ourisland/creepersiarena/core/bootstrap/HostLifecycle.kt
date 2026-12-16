package top.ourisland.creepersiarena.core.bootstrap

import java.util.concurrent.CompletableFuture
import java.util.concurrent.TimeUnit

internal class HostLifecycle {

    enum class State {

        STARTING,
        READY,
        STOPPING,
        STOPPED

    }

    @Volatile
    var state = State.STARTING
        private set

    private val stopped = CompletableFuture<Unit>()
    private var reload: CompletableFuture<Unit>? = null

    val terminated get() = stopped.isDone
    val ready get() = state == State.READY

    @Synchronized
    fun publish(bind: () -> Unit) {
        check(state == State.STARTING)
        bind()
        check(state == State.STARTING)
        state = State.READY
    }

    @Synchronized
    fun reload(start: () -> CompletableFuture<Unit>): CompletableFuture<Unit> {
        if (!ready || reload?.isDone == false) {
            val reason = if (ready) "Reload in progress" else "Plugin is not ready for reload"
            return CompletableFuture.failedFuture(IllegalStateException(reason))
        }
        return start().also { reload = it }
    }

    fun stop(release: () -> Unit) {
        val pending = synchronized(this) {
            if (state == State.STOPPING || state == State.STOPPED) return
            state = State.STOPPING
            reload
        }
        pending?.cancel(false)
        try {
            release()
        } catch (failure: Throwable) {
            finish(failure)
        }
    }

    fun finish(failure: Throwable?) {
        state = State.STOPPED
        if (failure == null) stopped.complete(Unit)
        else stopped.completeExceptionally(failure)
    }

    fun awaitStop() {
        stopped.get(60, TimeUnit.SECONDS)
    }

}
