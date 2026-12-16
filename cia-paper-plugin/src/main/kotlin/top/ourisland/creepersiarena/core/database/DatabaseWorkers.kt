package top.ourisland.creepersiarena.core.database

import java.util.concurrent.*

class DatabaseWorkers(
    threads: Int,
    capacity: Int
) : AutoCloseable {

    private val factory = Thread.ofPlatform().daemon().name("CIA-Database-", 1).factory()
    private val writer = pool(
        1,
        Math.addExact(capacity.coerceAtLeast(1), 1)
    )
    private val readers = when {
        threads > 1 -> pool(threads - 1, capacity)
        else -> writer
    }

    private fun pool(threads: Int, capacity: Int) =
        ThreadPoolExecutor(
            threads,
            threads,
            30,
            TimeUnit.SECONDS,
            ArrayBlockingQueue(capacity.coerceAtLeast(1)),
            factory,
            ThreadPoolExecutor.AbortPolicy(),
        )

    fun <T> read(work: () -> T): CompletableFuture<T> =
        submit(readers, work)

    fun <T> write(work: () -> T): CompletableFuture<T> =
        submit(writer, work)

    @Synchronized
    fun finish(flush: () -> Unit): CompletableFuture<Unit> {
        val task = Query(flush)
        writer.execute(task)
        writer.shutdown()
        readers.shutdown()
        return task.result
    }

    @Synchronized
    private fun <T> submit(pool: ThreadPoolExecutor, work: () -> T): CompletableFuture<T> {
        val task = Query(work)
        try {
            if (pool === writer && writer.queue.remainingCapacity() == 1) {
                throw RejectedExecutionException("Last writer slot reserved for shutdown")
            }
            pool.execute(task)
        } catch (rejected: RejectedExecutionException) {
            task.result.completeExceptionally(rejected)
        }
        return task.result
    }

    private class Query<T>(private val work: () -> T) : Runnable {

        val result = CompletableFuture<T>()

        override fun run() {
            if (result.isCancelled)
                return
            try {
                result.complete(work())
            } catch (failure: Throwable) {
                result.completeExceptionally(failure)
            }
        }

    }

    override fun close() {
        val pools = setOf(writer, readers)
        pools.forEach { it.shutdown() }
        val deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(30)
        var interrupted: InterruptedException? = null
        try {
            pools.forEach {
                it.awaitTermination(
                    deadline - System.nanoTime(),
                    TimeUnit.NANOSECONDS
                )
            }
        } catch (failure: InterruptedException) {
            interrupted = failure
            Thread.currentThread().interrupt()
        }
        val pending = pools.filterNot { it.isTerminated }
        if (pending.isEmpty() && interrupted == null) return
        val active = pending.sumOf { it.activeCount }
        val queued = pending.flatMap { it.shutdownNow() }
        queued.forEach { (it as Query<*>).result.cancel(false) }
        throw IllegalStateException(
            "Database drain incomplete: $active running, ${queued.size} queued",
            interrupted,
        )
    }

}
