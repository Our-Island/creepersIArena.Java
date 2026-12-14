package top.ourisland.creepersiarena.game.runtime.player

import top.ourisland.creepersiarena.api.ability.CoreAbilities
import top.ourisland.creepersiarena.game.api.GameState
import top.ourisland.creepersiarena.game.api.Participation
import top.ourisland.creepersiarena.game.api.PlayerState
import top.ourisland.creepersiarena.game.api.player.Deadline
import top.ourisland.creepersiarena.game.api.player.Member
import top.ourisland.creepersiarena.game.runtime.player.PlayerAction.*

private fun <S : GameState> PlayerReducer<S>.isActiveParticipant(
    token: Participation
): Boolean =
    members[token.player]?.participation == token

internal fun <S : GameState> PlayerReducer<S>.handleDamage(
    member: Member,
    action: Damage
): Boolean {
    val token =
        member.participation?.takeIf { member.state == PlayerState.IN_GAME }
            ?: return false

    val attacker = action.attacker
    if (attacker != null && !isActiveParticipant(attacker))
        return false

    combat = combat.damage(token, action)
    return true
}

internal fun <S : GameState> PlayerReducer<S>.handleDeath(
    member: Member,
    action: Death
): Boolean {
    val token =
        member.participation?.takeIf { member.state == PlayerState.IN_GAME }
            ?: return false

    val streaks = rules.enabled(before, member, CoreAbilities.KILL_STREAK)
    val fallback = action.fallback?.takeIf(::isActiveParticipant)
    val (history, result) = combat.death(
        token,
        streaks,
        action.copy(fallback = fallback)
    )
    combat = history
    effects += result

    samplePositions()
    val next = member.copy(dead = true, leave = null)
    save(next)
    present(next, Presentation.AwaitRespawn)
    val killer = result.killer?.let { token ->
        before.members[token.player]?.takeIf { it.participation == token }
    }
    return applyStep(rules.death(before, member, killer))
}

internal fun <S : GameState> PlayerReducer<S>.handleRespawn(
    member: Member,
    action: PlayerAction
): Boolean {
    if (!member.dead || member.deferred != null)
        return false

    val plan = before.respawnPlan(member)
    if (action is RespawnAt && action.plan != plan)
        return false

    val destination = plan.destination
    when {
        plan.nextTick -> {
            val pending = member.copy(operation = input.id, deferred = plan)
            save(pending)
            present(pending, Presentation.NextTick)
        }

        destination != null -> enter(member, destination, plan.point)
        else -> countdown(member, plan.seconds, action == ObservedRespawn)
    }

    return true
}

internal fun <S : GameState> PlayerReducer<S>.handleCompleteRespawn(member: Member): Boolean {
    val plan = member.deferred
        ?: return false

    enter(member, requireNotNull(plan.destination), plan.point)
    return true
}

private fun <S : GameState> PlayerReducer<S>.countdown(
    member: Member,
    seconds: Int,
    observed: Boolean
) {
    val next = member.copy(
        state = PlayerState.RESPAWN,
        operation = input.id,
        respawn = Deadline(input.id, seconds),
        leave = null,
        dead = false
    )
    save(next)
    lobby(
        next,
        settings.death,
        if (observed) Kit.OBSERVED_DEATH else Kit.DEATH
    )
}
