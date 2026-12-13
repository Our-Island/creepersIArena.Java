package top.ourisland.creepersiarena.game.runtime.player

import top.ourisland.creepersiarena.api.job.JobId
import top.ourisland.creepersiarena.game.api.*
import top.ourisland.creepersiarena.game.api.player.*
import top.ourisland.creepersiarena.game.runtime.GameSessionManager
import top.ourisland.creepersiarena.game.runtime.RunningSession
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

class GameCoordinator(
    private val connections: PlayerLifecycleManager,
    private val sessions: GameSessionManager,
    private val preferredJob: (PlayerId) -> JobId? = { null },
    private val hub: suspend (Connection) -> Unit
) {

    private val lifecycle = Mutex()
    private var closed = false
    private var settings: ((Creation) -> PlayerSettings)? = null

    suspend fun login(player: PlayerId): Connection = lifecycle.withLock {
        check(!closed)
        val connection = connections.connect(player)
        try {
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
    ): Boolean = lifecycle.withLock {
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
            val session = sessions.start(mode, arena)
            try {
                settings?.let { session.accept(ReloadPlayers(it(session.context))) }
                for (connection in connections.snapshot()) attach(connection, session)
                session
            } catch (failure: Throwable) {
                withContext(NonCancellable) {
                    sessions.end(session.snapshot().session(), "player setup failed")
                }
                throw failure
            }
        }

    suspend fun reload(
        online: Collection<PlayerId>,
        settings: (Creation) -> PlayerSettings
    ) = lifecycle.withLock {
        check(!closed)
        val session = sessions.active()
        session?.accept(ReloadPlayers(settings(session.context)))
        this.settings = settings
        for (player in online.distinct()) {
            val connection = connections.restore(player)
            val roster = session?.snapshot() as? RosterSnapshot<*>
            if (session == null) hub(connection)
            else if (roster?.members?.get(player)?.connection != connection)
                session.accept(Login(connection, preferredJob(player), restoring = true))
        }
    }

    suspend fun end(expected: GameSessionId) = lifecycle.withLock {
        if (sessions.active()?.snapshot()?.session() != expected) return@withLock
        sessions.end(expected, "return to hub")
        for (connection in connections.snapshot()) hub(connection)
    }

    suspend fun close() = lifecycle.withLock {
        closed = true
        try {
            sessions.close()
        } finally {
            connections.close()
        }
    }

    private suspend fun attach(connection: Connection, session: RunningSession?) {
        if (session == null) hub(connection)
        else session.accept(Login(connection, preferredJob(connection.player)))
    }

    private suspend fun RunningSession.accept(command: GameCommand) {
        val receipt = withContext(NonCancellable) {
            sessions.deliverLifecycle(this@accept, command)
        }
        check(receipt.outcome == Outcome.ACCEPTED) { "$command returned $receipt" }
    }

}
