package top.ourisland.creepersiarena.game.runtime.player

import top.ourisland.creepersiarena.game.api.*
import top.ourisland.creepersiarena.game.api.player.*
import top.ourisland.creepersiarena.game.runtime.player.PlayerAction.*

internal data object RotateArena : GameEffect

internal class PlayerReducer<S : GameState>(
    val before: RosterSnapshot<S>,
    val rules: PlayerRules<S>,
    val connections: PlayerLifecycleManager,
    val input: Envelope
) {

    var mode = before.mode
    var settings = before.settings
        private set
    var combat = before.combat
    val members = before.members.toMutableMap()
    val effects = mutableListOf<GameEffect>()
    var rotateArena = false
        private set

    fun reduce(): Transition<RosterSnapshot<S>> {
        val accepted = when (val command = input.command) {
            is Login -> login(command)
            is Disconnect -> disconnect(command)
            is ReloadPlayers -> reload(command)
            is PlayerInput -> handle(command)
            is LogicalStep -> advance(command)
            else -> applyStep(rules.command(mode, input, before.members))
        }

        if (!accepted) return Transition(before, emptyList(), false)

        val phase = rules.phase(mode)
        if (!rotateArena && phase != before.phase()) renewTimers()
        if (rotateArena) effects += RotateArena
        return Transition(view(before.revision() + 1), effects, true)
    }

    fun samplePositions() {
        members.replaceAll { _, member ->
            val point = connections.position(before.session(), member)
            if (point == null || point == member.position)
                member
            else
                member.copy(position = point)
        }
    }

    private fun reload(command: ReloadPlayers): Boolean {
        settings = command.settings
        if (!command.refreshKits) return true
        members.values.forEach {
            if (it.state == PlayerState.HUB || it.state == PlayerState.RESPAWN)
                refresh(it)
        }
        return true
    }

    fun applyStep(step: ModeStep<S>?): Boolean {
        if (step == null)
            return false

        mode = step.state
        rotateArena = step.rotateArena
        effects += step.effects
        step.actions.forEach { (target, destination) ->
            val member = members[target.connection.player] ?: return@forEach
            if (member.connection != target.connection
                || member.participation != target.participation
                || member.operation != target.operation
            ) return@forEach

            when (destination) {
                Destination.Hub ->
                    leave(member)

                is Destination.Spectate ->
                    enter(
                        member,
                        Destination.Spectate(destination.point ?: settings.death)
                    )

                else -> enter(member, destination)
            }
        }
        return true
    }

    private fun handle(command: PlayerInput): Boolean {
        val member = members[command.connection.player] ?: return false
        if (!isValidSession(member, command)) return false
        if (member.dead && !command.action.allowedWhileDead) return false

        return when (val action = command.action) {
            is Join ->
                handleJoin(member, action)

            is SelectJob ->
                handleSelectJob(member, action)

            is SelectTeam ->
                team(member, action.team)

            RefreshKit -> {
                if (!member.state.isLobbyState && !rules.showJobs(mode, member)) return false
                refresh(member)
                true
            }

            ToggleReady ->
                toggleReady(member)

            CycleTeam ->
                handleCycleTeam(member)

            NextPage ->
                handleNextPage(member)

            Leave ->
                handleLeave(member)

            CancelLeave ->
                handleCancelLeave(member)

            is EnterZone ->
                handleEnterZone(member, action)

            ExitZone -> {
                save(member.copy(entrance = null))
                true
            }

            is CheckZone ->
                handleCheckZone(member, action)

            is Damage ->
                handleDamage(member, action)

            is Death ->
                handleDeath(member, action)

            ObservedRespawn, is RespawnAt ->
                handleRespawn(member, action)

            CompleteRespawn ->
                handleCompleteRespawn(member)
        }
    }

    private fun isValidSession(member: Member, command: PlayerInput): Boolean =
        member.connection == command.connection
                && member.operation == command.operation
                && connections.current(member.connection)

    private val PlayerAction.allowedWhileDead: Boolean
        get() = when (this) {
            is RespawnAt, CompleteRespawn, ObservedRespawn -> true
            else -> false
        }

    fun view(revision: Long = before.revision()) =
        RosterSnapshot(
            before.session(),
            revision,
            rules,
            mode,
            settings,
            members,
            combat,
        )

    fun participation(connection: Connection) =
        Participation(
            connection.player,
            connection.id,
            input.id.value
        )

    fun save(member: Member) {
        members[member.connection.player] = member
    }

}
