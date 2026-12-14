package top.ourisland.creepersiarena.game.runtime.player

import top.ourisland.creepersiarena.api.game.mode.context.JoinSource
import top.ourisland.creepersiarena.game.api.GameState
import top.ourisland.creepersiarena.game.api.PlayerState
import top.ourisland.creepersiarena.game.api.player.Deadline
import top.ourisland.creepersiarena.game.api.player.Destination
import top.ourisland.creepersiarena.game.api.player.Member
import top.ourisland.creepersiarena.game.api.player.Point
import top.ourisland.creepersiarena.game.runtime.player.PlayerAction.*

private fun <S : GameState> PlayerReducer<S>.canEnterZone(member: Member): Boolean =
    member.state == PlayerState.HUB && rules.allowEntrance(mode, member)

internal fun <S : GameState> PlayerReducer<S>.handleJoin(
    member: Member,
    action: Join
): Boolean =
    if (action.source != JoinSource.HUB_REQUEST || member.state != PlayerState.HUB)
        false
    else {
        join(member, action.source)
        true
    }

internal fun <S : GameState> PlayerReducer<S>.handleLeave(member: Member): Boolean {
    when (member.state) {
        PlayerState.HUB -> {
            val next = member.copy(leave = null, respawn = null)
            save(next)
            present(next, Presentation.AlreadyInHub)
        }

        PlayerState.IN_GAME if settings.leaveSeconds > 0 ->
            save(member.copy(leave = Deadline(input.id, settings.leaveSeconds)))

        else -> leave(member)
    }
    return true
}

internal fun <S : GameState> PlayerReducer<S>.handleCancelLeave(member: Member): Boolean {
    if (member.leave == null)
        return false

    save(member.copy(leave = null))
    return true
}

internal fun <S : GameState> PlayerReducer<S>.handleEnterZone(
    member: Member,
    action: EnterZone
): Boolean {
    if (member.entrance != null || !canEnterZone(member))
        return false

    val next = member.copy(entrance = input.id)
    save(next)
    present(
        next,
        Presentation.CheckEntrance(input.id, action.ticks)
    )
    return true
}

internal fun <S : GameState> PlayerReducer<S>.handleCheckZone(
    member: Member,
    action: CheckZone
): Boolean {
    if (action.token != member.entrance)
        return false

    if (action.inside && canEnterZone(member)) {
        join(member, JoinSource.HUB_ENTRANCE)
    } else {
        save(member.copy(entrance = null))
    }
    return true
}

internal fun <S : GameState> PlayerReducer<S>.join(
    member: Member,
    source: JoinSource
) {
    samplePositions()
    val target = rules.join(mode, member, source)
    mode = rules.entered(mode, member, source)
    enter(member, target)
}

internal fun <S : GameState> PlayerReducer<S>.leave(member: Member) {
    detach(member)
    val detached = member.copy(
        participation = null,
        team = rules.teamAfterLeave(member)
    )
    when {
        member.dead -> awaitHub(detached)
        else -> enter(detached, Destination.Hub)
    }
}

internal fun <S : GameState> PlayerReducer<S>.awaitHub(member: Member) {
    val pending = member.copy(
        operation = input.id,
        state = PlayerState.HUB,
        leave = null,
        respawn = null,
        entrance = null,
        deferred = null,
        dead = true,
    )
    save(pending)
    if (!rotateArena && rules.phase(mode) == before.phase()) {
        present(pending, Presentation.AwaitRespawn)
    }
}

internal fun <S : GameState> PlayerReducer<S>.enter(
    member: Member,
    target: Destination,
    point: Point? = null
) {
    val connection = member.connection
    val token = member.participation
        ?: when (target) {
            Destination.Hub -> null
            else -> participation(connection)
        }
    val stage = when (target) {
        Destination.Hub,
        Destination.AttachedHub ->
            PlayerState.HUB

        Destination.Game ->
            PlayerState.IN_GAME

        is Destination.Spectate ->
            PlayerState.SPECTATE
    }
    val team = if (stage == PlayerState.IN_GAME) {
        rules.assignTeam(view(), member)
    } else member.team
    val next = member.copy(
        operation = input.id,
        team = team,
        participation = token,
        state = stage,
        leave = null,
        respawn = null,
        entrance = null,
        deferred = null,
        dead = false
    )
    save(next)
    when (target) {
        Destination.Hub ->
            lobby(next, settings.hub)

        Destination.AttachedHub ->
            lobby(next, settings.hub, Kit.ATTACHED_HUB)

        Destination.Game -> {
            val spawn = point
                ?: rules.spawn(view(), next)
                ?: settings.hub
            transfer(next, spawn)
            present(next, Presentation.EnterGame)
        }

        is Destination.Spectate -> {
            transfer(next, target.point ?: settings.spectator)
            present(next, Presentation.Spectator)
        }
    }
}
