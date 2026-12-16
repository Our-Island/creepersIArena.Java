package top.ourisland.creepersiarena.core.command.service

import top.ourisland.creepersiarena.game.api.ArenaId
import top.ourisland.creepersiarena.game.api.GameModeId
import kotlinx.coroutines.CancellationException

internal sealed interface GameSelection {

    val fallback: IllegalArgumentException?

    data class Started(
        val arena: ArenaId?,
        override val fallback: IllegalArgumentException? = null,
    ) : GameSelection

    data class Failed(
        val cause: Exception,
        override val fallback: IllegalArgumentException? = null,
    ) : GameSelection

}

internal suspend fun selectGame(
    mode: GameModeId,
    arena: ArenaId?,
    start: suspend (GameModeId, ArenaId?) -> Unit,
): GameSelection {
    suspend fun attempt(
        target: ArenaId?,
        fallback: IllegalArgumentException? = null,
    ): GameSelection =
        try {
            start(mode, target)
            GameSelection.Started(target, fallback)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (failure: Exception) {
            GameSelection.Failed(failure, fallback)
        }

    val result = attempt(arena)
    if (arena == null || result !is GameSelection.Failed) return result
    val rejected = result.cause as? IllegalArgumentException ?: return result
    return attempt(null, rejected)
}
