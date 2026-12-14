package top.ourisland.creepersiarena.game.runtime.player

import top.ourisland.creepersiarena.api.game.mode.context.JoinSource
import top.ourisland.creepersiarena.api.game.team.TeamId
import top.ourisland.creepersiarena.game.api.GameState
import top.ourisland.creepersiarena.game.api.PlayerState
import top.ourisland.creepersiarena.game.api.player.Member
import top.ourisland.creepersiarena.game.runtime.player.PlayerAction.SelectJob

internal fun <S : GameState> PlayerReducer<S>.login(command: Login): Boolean {
    val connection = command.connection
    if (!connections.current(connection))
        return false

    val old = members[connection.player]
    if (old?.connection == connection)
        return false

    old?.let(::detach)
    val member = Member(
        connection,
        input.id,
        job = command.selection.job,
        team = command.selection.team,
        page = command.selection.page,
    )

    when {
        command.awaitingHub -> awaitHub(member)
        command.restoring -> {
            save(member)
            refresh(member)
        }

        else -> join(member, JoinSource.SERVER_JOIN)
    }
    return true
}

internal fun <S : GameState> PlayerReducer<S>.disconnect(command: Disconnect): Boolean {
    val member = members[command.connection.player]
        ?: return false

    if (member.connection != command.connection)
        return false

    detach(member)
    members.remove(command.connection.player)
    return true
}

internal fun <S : GameState> PlayerReducer<S>.handleSelectJob(
    member: Member,
    action: SelectJob
): Boolean {
    if (!rules.allowJobs(mode, member) || action.job !in settings.jobs)
        return false

    val next = member.copy(job = action.job)
    save(next)
    present(next, Presentation.SaveJob(action.job))
    refresh(next)
    return true
}

internal fun <S : GameState> PlayerReducer<S>.toggleReady(member: Member): Boolean {
    if (member.state != PlayerState.HUB || !rules.canToggleReady(mode, member))
        return false
    val token = if (member.participation == null) {
        participation(member.connection)
    } else {
        detach(member)
        null
    }
    val next = member.copy(operation = input.id, participation = token, entrance = null)
    save(next)
    present(next, Presentation.Refresh(Kit.READY))
    return true
}

internal fun <S : GameState> PlayerReducer<S>.handleCycleTeam(member: Member): Boolean {
    val choices = rules.teams(mode, member)
    val nextIndex = (member.team?.let(choices::indexOf) ?: -1) + 1
    return team(member, choices.getOrNull(nextIndex))
}

internal fun <S : GameState> PlayerReducer<S>.handleNextPage(member: Member): Boolean {
    if (!rules.showJobs(mode, member))
        return false

    val next = member.copy(page = (member.page + 1) % settings.pages)
    save(next)
    refresh(next)
    return true
}

internal fun <S : GameState> PlayerReducer<S>.team(
    member: Member,
    team: TeamId?
): Boolean {
    if (member.state != PlayerState.HUB)
        return false

    val choices = rules.teams(mode, member)
    if (choices.isEmpty() || team != null && team !in choices)
        return false

    val next = member.copy(team = team)
    save(next)
    refresh(next)
    return true
}

internal fun <S : GameState> PlayerReducer<S>.detach(member: Member) {
    val token = member.participation
        ?: return

    mode = rules.leave(mode, member)
    combat = combat.forget(token)
}
