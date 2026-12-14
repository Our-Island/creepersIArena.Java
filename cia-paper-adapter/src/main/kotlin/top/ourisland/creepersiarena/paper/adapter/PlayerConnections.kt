package top.ourisland.creepersiarena.paper.adapter

import org.bukkit.entity.Player
import org.bukkit.event.EventHandler
import org.bukkit.event.EventPriority
import org.bukkit.event.Listener
import org.bukkit.event.player.PlayerJoinEvent
import org.bukkit.event.player.PlayerKickEvent
import org.bukkit.event.player.PlayerQuitEvent
import org.slf4j.Logger
import top.ourisland.creepersiarena.api.job.JobId
import top.ourisland.creepersiarena.game.api.PlayerId
import top.ourisland.creepersiarena.game.api.player.Connection
import top.ourisland.creepersiarena.game.runtime.player.Departure
import top.ourisland.creepersiarena.game.runtime.player.GameCoordinator
import top.ourisland.creepersiarena.paper.api.TaskResult
import java.lang.ref.WeakReference
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.*

class PlayerConnections(
    private val scope: CoroutineScope,
    private val scheduler: PaperScheduler,
    private val coordinator: GameCoordinator,
    private val logger: Logger,
    private val preferredJob: (Player) -> JobId? = { null },
) : Listener {

    private class Login(player: Player) {

        val entity = WeakReference(player)
        val connection = CompletableDeferred<Connection?>()

    }

    private val logins = ConcurrentHashMap<PlayerId, Login>()

    @EventHandler(priority = EventPriority.MONITOR)
    fun onJoin(event: PlayerJoinEvent) =
        attach(event.player, restoring = false)

    fun restore(online: Collection<Player>) {
        online.forEach { attach(it, restoring = true) }
    }

    private fun attach(player: Player, restoring: Boolean) {
        val id = PlayerId(player.uniqueId)
        val login = Login(player)
        val chosen = logins.compute(id) { _, existing ->
            when {
                existing == null -> login
                restoring || existing.entity.get() === player -> existing
                else -> login
            }
        }
        if (chosen !== login) return

        fun abandon() {
            logins.remove(id, login)
            login.connection.complete(null)
        }

        val task = scheduler.withEntity(id.value, 1) { entity ->
            if (logins[id] !== login || login.entity.get() !== entity || !player.isOnline) {
                abandon()
                return@withEntity
            }

            scope.launch(start = CoroutineStart.UNDISPATCHED) {
                try {
                    val job = preferredJob(player)
                    val connection = coordinator.loginIfCurrent(id, job) { logins[id] === login }
                    login.connection.complete(connection)
                } catch (error: Throwable) {
                    abandon()
                    ensureActive()
                    logger.error("Login failed for {}", id, error)
                }
            }.invokeOnCompletion { failure ->
                if (failure != null) abandon()
            }
        }

        task.completion().whenComplete { result, error ->
            if (result != TaskResult.COMPLETED) abandon()
            if (error != null || result == TaskResult.REJECTED)
                logger.error("Login task failed for {}", id, error)
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    fun onQuit(event: PlayerQuitEvent) =
        depart(event.player, Departure.QUIT)

    @EventHandler(priority = EventPriority.MONITOR)
    fun onKick(event: PlayerKickEvent) =
        depart(event.player, Departure.KICK)

    private fun depart(player: Player, reason: Departure) {
        val id = PlayerId(player.uniqueId)
        val login = logins[id]
            ?: return

        if (login.entity.get() !== player || !logins.remove(id, login))
            return

        scope.launch(start = CoroutineStart.UNDISPATCHED) {
            val connection = login.connection.await()
                ?: return@launch

            try {
                coordinator.disconnect(connection, reason)
            } catch (error: Throwable) {
                ensureActive()
                logger.error("Disconnect failed for {}", id, error)
            }
        }
    }

}
