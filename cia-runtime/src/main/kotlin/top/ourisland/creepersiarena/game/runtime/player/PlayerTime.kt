package top.ourisland.creepersiarena.game.runtime.player

import top.ourisland.creepersiarena.game.api.GameState
import top.ourisland.creepersiarena.game.api.player.Destination

internal fun <S : GameState> PlayerReducer<S>.renewTimers() =
    members.values.forEach {
        when {
            it.deferred != null -> present(it, Presentation.NextTick)
            it.dead -> present(it, Presentation.AwaitRespawn)
            it.entrance != null -> save(it.copy(entrance = null))
        }
    }

internal fun <S : GameState> PlayerReducer<S>.advance(command: LogicalStep): Boolean {
    samplePositions()
    if (!applyStep(rules.advance(view(), command.observation))) return false

    members.values.toList().forEach {
        val timer = it.respawn ?: return@forEach
        if (timer.seconds <= 1) {
            enter(it, Destination.Game)
        } else {
            save(it.copy(respawn = timer.copy(seconds = timer.seconds - 1)))
        }
    }

    members.values.toList().forEach {
        val timer = it.leave ?: return@forEach
        if (timer.seconds <= 1) {
            leave(it)
        } else {
            present(it, Presentation.LeaveCountdown(timer))
            save(it.copy(leave = timer.copy(seconds = timer.seconds - 1)))
        }
    }

    combat = combat.advance()
    return true
}
