package top.ourisland.creepersiarena.game.runtime.player

import top.ourisland.creepersiarena.api.ability.CoreAbilities
import top.ourisland.creepersiarena.api.game.mode.context.JoinSource
import top.ourisland.creepersiarena.api.game.team.TeamId
import top.ourisland.creepersiarena.game.api.*
import top.ourisland.creepersiarena.game.api.player.*
import top.ourisland.creepersiarena.game.runtime.player.PlayerAction.*

internal data object RotateArena : GameEffect

internal class PlayerReducer<S : GameState>(
    private val before: RosterSnapshot<S>,
    private val rules: PlayerRules<S>,
    private val connections: PlayerLifecycleManager,
    private val input: Envelope
) {

    private var mode = before.mode
    private var settings = before.settings
    private var combat = before.combat
    private val members = before.members.toMutableMap()
    private val effects = mutableListOf<GameEffect>()
    private var rotateArena = false

    fun reduce(): Transition<RosterSnapshot<S>> {
        val accepted = when (val command = input.command) {
            is Login -> login(command)
            is Disconnect -> disconnect(command)
            is ReloadPlayers -> reload(command)
            is PlayerInput -> apply(command)
            is LogicalStep -> advance(command)
            else -> applyStep(rules.command(mode, input, before.members))
        }

        if (!accepted)
            return Transition(
                before,
                emptyList(),
                false
            )

        val phase = rules.phase(mode)
        if (!rotateArena && phase != before.phase()) renewTimers()
        if (rotateArena) effects += RotateArena
        val next = RosterSnapshot(
            before.session(),
            before.revision() + 1,
            rules,
            mode,
            settings,
            members,
            combat
        )
        return Transition(
            next,
            effects,
            true
        )
    }

    private fun samplePositions() {
        members.replaceAll { _, member ->
            val point = connections.position(before.session(), member)
            if (point == null || point == member.position)
                member
            else
                member.copy(position = point)
        }
    }

    private fun renewTimers() =
        members.values.forEach {
            when {
                it.deferred != null -> present(it, Presentation.NextTick)
                it.dead -> present(it, Presentation.AwaitRespawn)
                it.entrance != null -> save(it.copy(entrance = null))
            }
        }

    private fun login(command: Login): Boolean {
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

    private fun disconnect(command: Disconnect): Boolean {
        val member = members[command.connection.player]
            ?: return false

        if (member.connection != command.connection)
            return false

        detach(member)
        members.remove(command.connection.player)
        return true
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

    private fun applyStep(step: ModeStep<S>?): Boolean {
        if (step == null)
            return false

        mode = step.state
        rotateArena = step.rotateArena
        effects += step.effects
        step.actions.forEach { (target, destination) ->
            val member = members[target.connection.player] ?: return@forEach
            if (member.connection != target.connection ||
                member.participation != target.participation ||
                member.operation != target.operation
            ) return@forEach

            when (destination) {
                Destination.Hub ->
                    leave(member)

                is Destination.Spectate ->
                    enter(
                        member,
                        Destination.Spectate(destination.point ?: settings.death)
                    )

                else -> enter(
                    member,
                    destination
                )
            }
        }
        return true
    }

    private fun advance(command: LogicalStep): Boolean {
        samplePositions()
        if (!applyStep(rules.advance(view(), command.observation))) return false

        for (member in members.values.toList()) {
            val timer = member.respawn ?: continue
            if (timer.seconds <= 1) {
                enter(member, Destination.Game)
            } else {
                save(member.copy(respawn = timer.copy(seconds = timer.seconds - 1)))
            }
        }

        for (member in members.values.toList()) {
            val timer = member.leave ?: continue
            if (timer.seconds <= 1) {
                leave(member)
            } else {
                present(member, Presentation.LeaveCountdown(timer))
                save(member.copy(leave = timer.copy(seconds = timer.seconds - 1)))
            }
        }

        combat = combat.advance()
        return true
    }

    private fun apply(command: PlayerInput): Boolean {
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

            ToggleReady -> toggleReady(member)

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

            ObservedRespawn,
            is RespawnAt ->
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

    private fun canEnterZone(member: Member): Boolean =
        member.state == PlayerState.HUB
                && rules.allowEntrance(mode, member)

    private fun isActiveParticipant(token: Participation): Boolean =
        members[token.player]?.participation == token

    private fun handleJoin(member: Member, action: Join): Boolean =
        if (action.source != JoinSource.HUB_REQUEST || member.state != PlayerState.HUB)
            false
        else {
            join(member, action.source)
            true
        }

    private fun handleSelectJob(member: Member, action: SelectJob): Boolean {
        if (!rules.allowJobs(mode, member) || action.job !in settings.jobs)
            return false

        val next = member.copy(job = action.job)
        save(next)
        present(next, Presentation.SaveJob(action.job))
        refresh(next)
        return true
    }

    private fun toggleReady(member: Member): Boolean {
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

    private fun handleCycleTeam(member: Member): Boolean {
        val choices = rules.teams(mode, member)
        val nextIndex = (member.team?.let(choices::indexOf) ?: -1) + 1
        return team(member, choices.getOrNull(nextIndex))
    }

    private fun handleNextPage(member: Member): Boolean {
        if (!rules.showJobs(mode, member))
            return false

        val next = member.copy(page = (member.page + 1) % settings.pages)
        save(next)
        refresh(next)
        return true
    }

    private fun handleLeave(member: Member): Boolean {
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

    private fun handleCancelLeave(member: Member): Boolean {
        if (member.leave == null)
            return false

        save(member.copy(leave = null))
        return true
    }

    private fun handleEnterZone(member: Member, action: EnterZone): Boolean {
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

    private fun handleCheckZone(member: Member, action: CheckZone): Boolean {
        if (action.token != member.entrance)
            return false

        if (action.inside && canEnterZone(member)) {
            join(member, JoinSource.HUB_ENTRANCE)
        } else {
            save(member.copy(entrance = null))
        }
        return true
    }

    private fun handleDamage(member: Member, action: Damage): Boolean {
        val token =
            member.participation?.takeIf { member.state == PlayerState.IN_GAME }
                ?: return false

        val attacker = action.attacker
        if (attacker != null && !isActiveParticipant(attacker))
            return false

        combat = combat.damage(token, action)
        return true
    }

    private fun handleDeath(member: Member, action: Death): Boolean {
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

    private fun handleRespawn(member: Member, action: PlayerAction): Boolean {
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

    private fun handleCompleteRespawn(member: Member): Boolean {
        val plan = member.deferred
            ?: return false

        enter(member, requireNotNull(plan.destination), plan.point)
        return true
    }

    private fun join(member: Member, source: JoinSource) {
        samplePositions()
        val target = rules.join(mode, member, source)
        mode = rules.entered(mode, member, source)
        enter(member, target)
    }

    private fun team(member: Member, team: TeamId?): Boolean {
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

    private fun detach(member: Member) {
        val token = member.participation
            ?: return

        mode = rules.leave(mode, member)
        combat = combat.forget(token)
    }

    private fun leave(member: Member) {
        detach(member)
        val detached = member.copy(participation = null, team = rules.teamAfterLeave(member))
        if (member.dead)
            awaitHub(detached)
        else
            enter(detached, Destination.Hub)
    }

    private fun awaitHub(member: Member) {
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

    private fun view() =
        RosterSnapshot(
            before.session(),
            before.revision(),
            rules,
            mode,
            settings,
            members,
            combat,
        )

    private fun participation(connection: Connection) =
        Participation(
            connection.player,
            connection.id,
            input.id.value
        )

    private fun enter(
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
                present(
                    next,
                    Presentation.EnterGame
                )
            }

            is Destination.Spectate -> {
                transfer(next, target.point ?: settings.spectator)
                present(
                    next,
                    Presentation.Spectator
                )
            }
        }
    }

    private fun countdown(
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
        lobby(next, settings.death, if (observed) Kit.OBSERVED_DEATH else Kit.DEATH)
    }

    private fun lobby(
        member: Member,
        point: Point,
        kit: Kit? = null
    ) {
        present(member, Presentation.Adventure)
        transfer(member, point)
        if (kit == null)
            refresh(member)
        else
            present(member, Presentation.Refresh(kit))
    }

    private fun transfer(member: Member, point: Point) {
        save(member.copy(position = point))
        present(member, Presentation.Transfer(point))
    }

    private fun refresh(member: Member) {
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

    private fun present(member: Member, action: Presentation) {
        effects += PlayerEffect(
            before.session(),
            member.connection,
            member.operation,
            action
        )
    }

    private fun save(member: Member) {
        members[member.connection.player] = member
    }

}
