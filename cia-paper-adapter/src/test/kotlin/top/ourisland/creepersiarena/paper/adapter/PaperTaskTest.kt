package top.ourisland.creepersiarena.paper.adapter

import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import top.ourisland.creepersiarena.paper.api.TaskResult
import java.util.concurrent.CompletionException

class PaperTaskTest {

    @Test
    fun cancellationBeforeHandlePublicationPreventsExecution() {
        val task = PaperTask()
        var cancellations = 0

        task.close()
        task.bind { cancellations++ }
        task.run { fail("Cancelled task ran") }
        task.close()

        assertEquals(1, cancellations)
        assertEquals(TaskResult.CANCELLED, task.completion().toCompletableFuture().join())
    }

    @Test
    fun retirementIsTerminalEvenForRepeatingTasks() {
        var retirements = 0
        val task = PaperTask(repeating = true) { retirements++ }

        task.run {}
        assertFalse(task.completion().toCompletableFuture().isDone)
        task.retire()
        task.retire()
        task.close()

        assertEquals(1, retirements)
        assertEquals(TaskResult.RETIRED, task.completion().toCompletableFuture().join())
    }

    @Test
    fun failedActionStopsSchedulingAndPreservesCause() {
        val task = PaperTask(repeating = true)
        val error = IllegalStateException()
        task.run { throw error }

        val failure = assertThrows<CompletionException> {
            task.completion().toCompletableFuture().join()
        }
        assertSame(error, failure.cause)
    }

    @Test
    fun positionsUseFloorOnBothSidesOfNegativeChunkBoundaries() {
        val position = Position(
            java.util.UUID.randomUUID(),
            -0.01, 0.0, -16.01,
            0f, 0f
        )

        assertEquals(-1, position.region.chunkX)
        assertEquals(-2, position.region.chunkZ)
    }

}
