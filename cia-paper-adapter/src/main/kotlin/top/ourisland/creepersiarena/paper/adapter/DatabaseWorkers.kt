package top.ourisland.creepersiarena.paper.adapter

import java.util.concurrent.ArrayBlockingQueue
import java.util.concurrent.ThreadPoolExecutor
import java.util.concurrent.TimeUnit

object DatabaseWorkers {

    @JvmStatic
    fun create(threads: Int, capacity: Int): ThreadPoolExecutor {
        val size = threads.coerceAtLeast(1)
        val factory = Thread.ofPlatform().daemon().name("CIA-Database-", 1).factory()

        return ThreadPoolExecutor(
            size,
            size,
            30,
            TimeUnit.SECONDS,
            ArrayBlockingQueue(capacity.coerceAtLeast(1)),
            factory,
            ThreadPoolExecutor.AbortPolicy()
        )
    }

}
