package top.ourisland.creepersiarena.core.game

import org.bukkit.entity.Player
import org.slf4j.Logger
import top.ourisland.creepersiarena.api.ability.AbilityId
import top.ourisland.creepersiarena.api.job.JobId
import top.ourisland.creepersiarena.core.game.lobby.item.LobbyAction
import top.ourisland.creepersiarena.extension.runtime.ExtensionRuntime
import top.ourisland.creepersiarena.game.api.*
import top.ourisland.creepersiarena.game.api.player.*
import top.ourisland.creepersiarena.game.runtime.RunningSession
import top.ourisland.creepersiarena.game.runtime.player.PlayerAction
import top.ourisland.creepersiarena.game.runtime.player.PlayerInput
import top.ourisland.creepersiarena.game.runtime.player.RosterSnapshot
import java.util.*
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.launch

class SessionRoster(
    private val runtime: ExtensionRuntime,
    private val log: Logger,
    private val scope: CoroutineScope,
) : ReadyRequests {

    class Entry(
        val session: RunningSession,
        val roster: RosterSnapshot<*>,
        val member: Member,
    ) {

        fun submit(action: PlayerAction) = session.submit(
            Envelope(
                CommandId(UUID.randomUUID()),
                roster.session(),
                roster.revision(),
                roster.phase(),
                member.participation,
                PlayerInput(member, action),
            )
        )

    }

    fun active() = runtime.sessions.active()

    fun updateAbilities(
        resolve: (Creation) -> Map<AbilityId, AbilityRule>,
        fallback: DisabledRespawn,
    ) {
        scope.launch(start = CoroutineStart.UNDISPATCHED) {
            runtime.coordinator.updateAbilities(resolve, fallback)
        }
    }

    fun lookup(player: Player): Entry? {
        val session = runtime.sessions.active() ?: return null
        val roster = session.snapshot() as? RosterSnapshot<*> ?: return null
        val member = roster.members[PlayerId(player.uniqueId)] ?: return null
        if (!runtime.connections.current(member.connection)) return null
        return Entry(session, roster, member)
    }

    override fun toggle(view: RosterView<*>, member: Member) {
        val session = runtime.sessions.active() ?: return
        if (session.context.session != view.session() || view !is RosterSnapshot<*>) return
        if (view.members[member.connection.player] != member) return
        submit(Entry(session, view, member), PlayerAction.ToggleReady)
    }

    fun state(player: Player) =
        lookup(player)?.member?.state

    fun acceptsLobbyUiInput(player: Player): Boolean {
        val entry = lookup(player) ?: return false
        return entry.roster.acceptsLobbyInput(entry.member)
    }

    fun click(player: Player, action: LobbyAction?, job: JobId?) {
        val entry = lookup(player) ?: return
        if (!entry.roster.acceptsLobbyInput(entry.member)) return
        val input = when (action) {
            LobbyAction.JOB_PAGE_NEXT -> PlayerAction.NextPage
            LobbyAction.TEAM_CYCLE -> PlayerAction.CycleTeam
            LobbyAction.BACK_TO_HUB -> PlayerAction.Leave
            null -> PlayerAction.SelectJob(job ?: return)
        }
        submit(entry, input)
    }

    fun submit(entry: Entry, action: PlayerAction) {
        entry.submit(action).whenComplete { receipt, failure ->
            if (failure != null || receipt?.outcome != Outcome.ACCEPTED)
                log.warn(
                    "Action {} for {} returned {}",
                    action,
                    entry.member.connection,
                    receipt,
                    failure
                )
        }
    }

}
