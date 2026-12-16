package top.ourisland.creepersiarena.core.bootstrap

import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import java.util.concurrent.CompletableFuture
import java.util.concurrent.ExecutionException

class HostLifecycleTest {

    private val lifecycle = HostLifecycle()

    @Test
    fun failedPublicationNeverAdmitsReloadAndShutdownRunsOnce() {
        assertThrows<IllegalStateException> {
            lifecycle.publish { error("listener registration failed") }
        }
        assertFalse(lifecycle.ready)
        assertTrue(lifecycle.reload { fail("unexpected reload") }.isCompletedExceptionally)

        val failure = IllegalStateException("flush failed")
        lifecycle.stop { throw failure }
        lifecycle.stop { fail("duplicate cleanup") }
        assertTrue(lifecycle.terminated)
        repeat(2) {
            assertSame(
                failure,
                assertThrows<ExecutionException> { lifecycle.awaitStop() }.cause
            )
        }
    }

    @Test
    fun shutdownCancelsReloadAndFencesLatePublicationUntilDrainCompletes() {
        lifecycle.publish { assertFalse(lifecycle.ready) }
        val first = lifecycle.reload { CompletableFuture() }
        assertTrue(lifecycle.reload { fail("overlapping reload") }.isCompletedExceptionally)
        first.completeExceptionally(IllegalArgumentException())
        val retry = lifecycle.reload { CompletableFuture() }
        lifecycle.stop {
            assertTrue(retry.isCancelled)
            assertFalse(lifecycle.ready)
        }
        lifecycle.stop { fail("duplicate drain") }
        assertFalse(lifecycle.terminated)
        assertThrows<IllegalStateException> { lifecycle.publish {} }
        lifecycle.finish(null)
        assertTrue(lifecycle.terminated)
        lifecycle.awaitStop()
    }

}
