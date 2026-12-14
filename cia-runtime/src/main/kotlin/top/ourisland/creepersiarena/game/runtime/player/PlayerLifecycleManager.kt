package top.ourisland.creepersiarena.game.runtime.player

import top.ourisland.creepersiarena.game.api.*
import top.ourisland.creepersiarena.game.api.player.*
import java.util.*
import java.util.concurrent.ConcurrentHashMap

enum class Departure {

    QUIT,
    KICK,
    RECONNECT,
    SHUTDOWN

}

class PlayerLifecycleManager(
    private val retire: (Connection, Departure) -> Unit = { _, _ -> },
) : AutoCloseable {

    private data class Position(
        val session: GameSessionId,
        val operation: CommandId,
        val point: Point,
    )

    private class Online(player: PlayerId) {

        val connection = Connection(player, UUID.randomUUID())
        val data = ConcurrentHashMap<Scope, MutableMap<Field, Any>>()

        @Volatile
        var position: Position? = null

    }

    private data class Field(
        val id: ContentId,
        val type: Class<*>
    )

    private val online = ConcurrentHashMap<PlayerId, Online>()

    fun connect(player: PlayerId): Connection {
        val next = Online(player)
        online.put(player, next)?.let { retire(it.connection, Departure.RECONNECT) }
        return next.connection
    }

    fun restore(player: PlayerId): Connection =
        online.computeIfAbsent(player, ::Online).connection

    internal fun snapshot() =
        online.values.map { it.connection }

    fun current(connection: Connection) =
        current(connection.player) == connection

    fun current(player: PlayerId) =
        online[player]?.connection

    private fun online(connection: Connection) =
        online[connection.player]?.takeIf { it.connection == connection }

    fun recordPosition(
        session: GameSessionId,
        member: Member,
        point: Point
    ) {
        if (member.dead) return
        val entry = online(member.connection) ?: return
        entry.position = Position(session, member.operation, point)
    }

    internal fun position(
        session: GameSessionId,
        member: Member
    ): Point? {
        val sample = online(member.connection)?.position ?: return null
        return sample.point.takeIf {
            sample.session == session && sample.operation == member.operation
        }
    }

    fun disconnect(
        connection: Connection,
        reason: Departure
    ): Boolean {
        val entry = online[connection.player] ?: return false
        if (entry.connection != connection || !online.remove(connection.player, entry)) return false
        retire(connection, reason)
        return true
    }

    override fun close() {
        var failure: Throwable? = null
        snapshot().forEach {
            try {
                disconnect(it, Departure.SHUTDOWN)
            } catch (error: Throwable) {
                val first = failure
                when {
                    first == null -> failure = error
                    first !== error -> first.addSuppressed(error)
                }
            }
        }
        failure?.let { throw it }
    }

    fun scope(namespace: Namespace) =
        Scope(namespace)

    inner class Scope internal constructor(
        private val namespace: Namespace
    ) : SessionData, AutoCloseable {

        private var closed = false

        @Synchronized
        override fun current(player: PlayerId) =
            when {
                closed -> null
                else -> this@PlayerLifecycleManager.current(player)
            }

        private fun entry(connection: Connection) =
            when {
                closed -> null
                else -> online(connection)
            }

        override fun <T : Any> key(
            path: String,
            type: Class<T>
        ): SessionKey<T> {
            require(!type.isPrimitive) { "Session keys require a reference type" }
            val field = Field(ContentId(namespace, path), type)
            return object : SessionKey<T> {

                override val id = field.id

                override fun get(connection: Connection): T? =
                    synchronized(this@Scope) {
                        type.cast(entry(connection)?.data?.get(this@Scope)?.get(field))
                    }

                override fun put(connection: Connection, value: T?): Boolean =
                    synchronized(this@Scope) {
                        val data = entry(connection)?.data ?: return false
                        if (value == null) {
                            data[this@Scope]?.remove(field)
                        } else {
                            require(type.isInstance(value)) { "Invalid value for $id" }
                            data.computeIfAbsent(this@Scope) { mutableMapOf() }[field] = value
                        }
                        true
                    }

            }
        }

        @Synchronized
        override fun clear(connection: Connection) {
            entry(connection)?.data?.remove(this)
        }

        @Synchronized
        override fun close() {
            closed = true
            online.values.forEach { it.data.remove(this) }
        }

    }

}
