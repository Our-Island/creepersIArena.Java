package top.ourisland.creepersiarena.core.command.service

import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import top.ourisland.creepersiarena.game.api.ArenaId
import top.ourisland.creepersiarena.game.api.GameModeId
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.test.runTest

class GameSelectionTest {

    private val mode = GameModeId.parse("cia:battle")
    private val arena = ArenaId("arena")

    @Test
    fun rejectedArenaFallsBackOnceAndKeepsBothErrors() =
        runTest {
            val attempts = mutableListOf<ArenaId?>()
            val rejected = IllegalArgumentException("unknown arena")
            val unavailable = IllegalStateException("no arenas")
            val result = selectGame(mode, arena) { requested, selected ->
                assertEquals(mode, requested)
                attempts += selected
                if (selected != null) throw rejected
                throw unavailable
            }

            assertEquals(listOf(arena, null), attempts)
            assertSame(rejected, result.fallback)
            assertSame(
                unavailable,
                assertInstanceOf(
                    GameSelection.Failed::class.java,
                    result
                ).cause
            )
        }

    @Test
    fun automaticSelectionNeverRetries() =
        runTest {
            var attempts = 0
            val rejected = IllegalArgumentException("unknown mode")
            val result = selectGame(mode, null) { _, _ ->
                attempts++
                throw rejected
            }

            assertEquals(1, attempts)
            assertNull(result.fallback)
            assertSame(
                rejected,
                assertInstanceOf(
                    GameSelection.Failed::class.java,
                    result
                ).cause
            )
        }

    @Test
    fun cancellationDuringFallbackEscapesTheCommand() =
        runTest {
            val cancelled = CancellationException("disabled")
            val failure = assertThrows<CancellationException> {
                selectGame(mode, arena) { _, selected ->
                    require(selected == null)
                    throw cancelled
                }
            }
            assertSame(cancelled, failure)
        }

}
