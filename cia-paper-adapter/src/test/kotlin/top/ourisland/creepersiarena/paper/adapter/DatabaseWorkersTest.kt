package top.ourisland.creepersiarena.paper.adapter

import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test
import java.util.concurrent.CountDownLatch
import java.util.concurrent.ExecutionException
import java.util.concurrent.RejectedExecutionException
import java.util.concurrent.TimeUnit

class DatabaseWorkersTest {

    @Test
    fun finalFlushRunsAfterAcceptedWritesEvenWhenTheQueueIsFull() {
        DatabaseWorkers(1, 1).use { workers ->
            val started = CountDownLatch(1)
            val release = CountDownLatch(1)
            val writes = mutableListOf<Int>()
            workers.write {
                started.countDown()
                check(release.await(5, TimeUnit.SECONDS))
                writes.add(1)
            }
            try {
                assertTrue(started.await(5, TimeUnit.SECONDS))
                workers.write { writes.add(2) }
                assertTrue(workers.write { writes.add(3) }.isCompletedExceptionally)
                val flush = workers.finish { writes.add(4) }
                assertTrue(workers.write { writes.add(5) }.isCompletedExceptionally)
                release.countDown()
                flush.get(5, TimeUnit.SECONDS)
                assertEquals(listOf(1, 2, 4), writes)
            } finally {
                release.countDown()
            }
        }
    }

    @Test
    fun boundedWriterPreservesOrderWhileIndependentReadsContinue() {
        val workers = DatabaseWorkers(2, 2)
        val entered = CountDownLatch(1)
        val resume = CountDownLatch(1)
        val writes = mutableListOf<Int>()
        try {
            val first = workers.write {
                entered.countDown()
                check(resume.await(5, TimeUnit.SECONDS))
                writes.add(1)
            }
            assertTrue(entered.await(5, TimeUnit.SECONDS))
            val cancelled = workers.write { writes.add(2) }
            val last = workers.write { writes.add(3) }
            val rejected = workers.write { writes.add(4) }
            val error = assertThrows(ExecutionException::class.java) {
                rejected.get(5, TimeUnit.SECONDS)
            }
            assertInstanceOf(RejectedExecutionException::class.java, error.cause)
            assertEquals(42, workers.read { 42 }.get(5, TimeUnit.SECONDS))
            assertTrue(cancelled.cancel(false))
            resume.countDown()
            first.get(5, TimeUnit.SECONDS)
            last.get(5, TimeUnit.SECONDS)
            assertEquals(listOf(1, 3), writes)
        } finally {
            resume.countDown()
            workers.close()
        }
        assertTrue(workers.write { 5 }.isCompletedExceptionally)
    }

}
