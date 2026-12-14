package top.ourisland.creepersiarena.game.runtime.player

import top.ourisland.creepersiarena.game.api.GameState
import top.ourisland.creepersiarena.game.api.PlayerState
import top.ourisland.creepersiarena.game.api.player.Member
import top.ourisland.creepersiarena.game.api.player.Point

internal fun <S : GameState> PlayerReducer<S>.lobby(
    member: Member,
    point: Point,
    kit: Kit? = null
) {
    present(member, Presentation.Adventure)
    transfer(member, point)
    when (kit) {
        null -> refresh(member)
        else -> present(member, Presentation.Refresh(kit))
    }
}

internal fun <S : GameState> PlayerReducer<S>.transfer(member: Member, point: Point) {
    save(member.copy(position = point))
    present(member, Presentation.Transfer(point))
}

internal fun <S : GameState> PlayerReducer<S>.refresh(member: Member) {
    val kit = when (member.state) {
        PlayerState.HUB -> Kit.HUB
        PlayerState.RESPAWN -> Kit.DEATH
        PlayerState.IN_GAME -> when {
            rules.showJobs(mode, member) -> Kit.SELECTION
            else -> return
        }

        PlayerState.SPECTATE -> return
    }
    present(member, Presentation.Refresh(kit))
}

internal fun <S : GameState> PlayerReducer<S>.present(
    member: Member,
    action: Presentation
) {
    effects += PlayerEffect(
        before.session(),
        member.connection,
        member.operation,
        action
    )
}
