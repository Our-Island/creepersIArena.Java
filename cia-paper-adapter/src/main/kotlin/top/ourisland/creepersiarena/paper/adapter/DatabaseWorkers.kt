package top.ourisland.creepersiarena.paper.adapter

import java.util.concurrent.*
import java.util.function.Supplier

class DatabaseWorkers(threads: Int, capacity: Int) : AutoCloseable {

    private val factory = Thread.ofPlatform().daemon().name("CIA-Database-", 1).factory()
    private val writer = pool(1, Math.addExact(capacity.coerceAtLeast(1), 1))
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

    fun <T> read(work: Supplier<T>): CompletableFuture<T> =
        submit(readers, work)

    fun <T> write(work: Supplier<T>): CompletableFuture<T> =
        submit(writer, work)

    @Synchronized
    fun finish(flush: Runnable): CompletableFuture<Unit> {
        val task = Query(Supplier { flush.run() })
        writer.execute(task)
        writer.shutdown()
        readers.shutdown()
        return task.result
    }

    @Synchronized
    private fun <T> submit(pool: ThreadPoolExecutor, work: Supplier<T>): CompletableFuture<T> {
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

    private class Query<T>(private val work: Supplier<T>) : Runnable {

        val result = CompletableFuture<T>()

        override fun run() {
            if (result.isCancelled)
                return
            try {
                result.complete(work.get())
            } catch (failure: Throwable) {
                result.completeExceptionally(failure)
            }
        }

    }

    override fun close() {
        val pools = setOf(writer, readers)
        pools.forEach { it.shutdown() }
        val deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(30)
        try {
            for (pool in pools) {
                pool.awaitTermination(deadline - System.nanoTime(), TimeUnit.NANOSECONDS)
            }
        } catch (_: InterruptedException) {
            Thread.currentThread().interrupt()
        } finally {
            pools.forEach {
                if (it.isTerminated) return@forEach
                it.shutdownNow().forEach { task ->
                    (task as Query<*>).result.cancel(false)
                }
            }
        }
    }

}
