package top.ourisland.creepersiarena.game.runtime.player

import top.ourisland.creepersiarena.api.ability.AbilityId
import top.ourisland.creepersiarena.api.job.JobId
import top.ourisland.creepersiarena.game.api.*
import top.ourisland.creepersiarena.game.api.player.*
import top.ourisland.creepersiarena.game.runtime.GameSessionManager
import top.ourisland.creepersiarena.game.runtime.RunningSession
import kotlinx.coroutines.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

data class HubArrival(val connection: Connection, val selection: LobbySelection)

class GameCoordinator(
    private val connections: PlayerLifecycleManager,
    private val sessions: GameSessionManager,
    private val hub: suspend (HubArrival) -> Unit
) {

    private val data = connections.scope(Namespace.CORE)
    private val selections = data.key("lobby/selection", LobbySelection::class.java)
    private val lifecycle = Mutex()
    private var closed = false
    private var settings: ((Creation) -> PlayerSettings)? = null

    suspend fun login(player: PlayerId, job: JobId? = null): Connection =
        checkNotNull(loginIfCurrent(player, job) { true })

    suspend fun loginIfCurrent(
        player: PlayerId,
        job: JobId?,
        current: () -> Boolean,
    ): Connection? =
        lifecycle.withLock {
            if (!current()) return@withLock null
            check(!closed)
            val connection = connections.connect(player)
            try {
                selections.put(connection, LobbySelection(job, null, 0))
                attach(connection, sessions.active())
                connection
            } catch (failure: Throwable) {
                connections.disconnect(connection, Departure.QUIT)
                throw failure
            }
        }

    suspend fun disconnect(
        connection: Connection,
        reason: Departure
    ): Boolean =
        lifecycle.withLock {
            if (!connections.current(connection)) return@withLock false
            try {
                sessions.active()?.accept(Disconnect(connection, reason))
            } finally {
                connections.disconnect(connection, reason)
            }
            true
        }

    suspend fun start(mode: GameModeId, arena: ArenaId? = null): RunningSession =
        lifecycle.withLock {
            check(!closed)
            replace(mode, arena, rotating = false)
        }

    private suspend fun rotate(expected: Creation) {
        lifecycle.withLock {
            if (closed || sessions.active()?.context != expected) return
            replace(expected.mode, null, rotating = true)
        }
    }

    private suspend fun replace(
        mode: GameModeId,
        arena: ArenaId?,
        rotating: Boolean,
    ): RunningSession {
        val previous = sessions.active()
        val session = try {
            sessions.start(mode, arena, ::rotate)
        } catch (failure: Throwable) {
            if (previous != null && sessions.active() == null) {
                previous.rememberSelections()
                returnToHubAfterFailure(failure)
            }
            throw failure
        }
        try {
            previous?.rememberSelections()
            settings?.let { session.accept(ReloadPlayers(it(session.context))) }
            val last = previous?.snapshot() as? RosterSnapshot<*>
            for (connection in connections.snapshot()) {
                val member = last?.members?.get(connection.player)
                val waiting = member?.connection == connection &&
                        member.state == PlayerState.HUB && member.dead
                val login = Login(
                    connection,
                    selection(connection),
                    restoring = rotating,
                    awaitingHub = waiting,
                )
                session.accept(login)
            }
            return session
        } catch (failure: Throwable) {
            withContext(NonCancellable) {
                runCatching { sessions.end(session.context.session, "player setup failed") }
                        .onFailure { if (it !== failure) failure.addSuppressed(it) }
            }
            if (previous != null && sessions.active() == null) returnToHubAfterFailure(failure)
            throw failure
        }
    }

    private suspend fun returnToHubAfterFailure(failure: Throwable) {
        if (failure is CancellationException) return
        try {
            returnToHub(connections.snapshot())
        } catch (error: Throwable) {
            if (error !== failure) failure.addSuppressed(error)
        }
    }

    private suspend fun returnToHub(players: Collection<Connection>) =
        coroutineScope {
            val arrivals = players.map { HubArrival(it, selection(it)) }
            val failures = arrivals.map { arrival ->
                async { runCatching { hub(arrival) }.exceptionOrNull() }
            }.awaitAll().filterNotNull()
            val first = failures.firstOrNull() ?: return@coroutineScope
            failures.drop(1).filterNot { it === first }.forEach(first::addSuppressed)
            throw first
        }

    suspend fun updateAbilities(
        resolve: (Creation) -> Map<AbilityId, AbilityRule>,
        fallback: DisabledRespawn,
    ) =
        lifecycle.withLock {
            if (closed) return@withLock
            val session = sessions.active() ?: return@withLock
            val roster = session.snapshot() as? RosterSnapshot<*> ?: return@withLock
            val updated = roster.settings.withAbilities(resolve(session.context), fallback)
            session.accept(ReloadPlayers(updated, refreshKits = false))
        }

    suspend fun reload(
        online: Collection<PlayerId>? = null,
        prepare: suspend (Creation?) -> PlayerSettings? = { null },
        rollback: suspend (Throwable) -> Unit = {},
        settings: (Creation) -> PlayerSettings,
    ) =
        lifecycle.withLock {
            check(!closed)
            val session = sessions.active()
            try {
                val prepared = prepare(session?.context)
                session?.accept(ReloadPlayers(prepared ?: settings(session.context)))
                this.settings = settings
            } catch (failure: Throwable) {
                try {
                    rollback(failure)
                } catch (error: Throwable) {
                    if (error !== failure) failure.addSuppressed(error)
                }
                throw failure
            }
            val current = online?.distinct()?.map(connections::restore) ?: connections.snapshot()
            if (session == null) return@withLock returnToHub(current)
            current.forEach {
                val roster = session.snapshot() as? RosterSnapshot<*>
                if (roster?.members?.get(it.player)?.connection != it)
                    session.accept(Login(it, selection(it), restoring = true))
            }
        }

    suspend fun end(expected: GameSessionId) = lifecycle.withLock {
        val session = sessions.active() ?: return@withLock
        if (session.context.session != expected) return@withLock
        sessions.end(expected, "return to hub")
        session.rememberSelections()
        returnToHub(connections.snapshot())
    }

    suspend fun stopSessions() =
        lifecycle.withLock {
            if (closed) return@withLock
            closed = true
            data.use {
                sessions.close()
            }
        }

    suspend fun close() =
        connections.use {
            stopSessions()
        }

    private fun RunningSession.rememberSelections() {
        val roster = snapshot() as? RosterSnapshot<*> ?: return
        roster.members.values.forEach {
            selections.put(it.connection, roster.selectionAfterLeave(it))
        }
    }

    private fun selection(connection: Connection) =
        selections[connection] ?: LobbySelection(null, null, 0)

    private suspend fun attach(connection: Connection, session: RunningSession?) =
        when (session) {
            null -> hub(HubArrival(connection, selection(connection)))
            else -> session.accept(Login(connection, selection(connection)))
        }

    private suspend fun RunningSession.accept(command: GameCommand) {
        val receipt = withContext(NonCancellable) {
            sessions.deliverLifecycle(this@accept, command)
        }
        check(receipt.outcome == Outcome.ACCEPTED) { "$command returned $receipt" }
    }

}
