package top.ourisland.creepersiarena.extension.runtime

import top.ourisland.creepersiarena.extension.api.Descriptor
import top.ourisland.creepersiarena.extension.api.ExtensionDefinition
import top.ourisland.creepersiarena.extension.api.ExtensionId
import top.ourisland.creepersiarena.extension.api.ICiaExtension
import top.ourisland.creepersiarena.game.api.*
import top.ourisland.creepersiarena.game.api.player.RosterView
import top.ourisland.creepersiarena.game.runtime.GameEffectDispatcher
import top.ourisland.creepersiarena.game.runtime.RunningSession
import top.ourisland.creepersiarena.game.runtime.SessionHooks
import top.ourisland.creepersiarena.game.runtime.player.LogicalStep
import top.ourisland.creepersiarena.game.runtime.player.PlayerLifecycleManager
import top.ourisland.creepersiarena.game.runtime.player.SessionPlayerModes
import java.nio.file.Path
import java.util.*
import kotlin.coroutines.CoroutineContext
import kotlin.io.path.createDirectories
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.*
import kotlinx.coroutines.future.await
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

internal class ExtensionRegistry(
    private val dataDirectory: Path,
    services: Map<Class<*>, Any> = emptyMap(),
    private val fileContext: CoroutineContext = Dispatchers.IO,
    private val connections: PlayerLifecycleManager = PlayerLifecycleManager(),
) : GameEffectDispatcher, SessionHooks {

    private class Session(val owner: Registration) {

        val effects = mutableSetOf<Job>()
        val clock = Mutex()
        var pendingStep: Envelope? = null
        var closed = false

    }

    private val sessions = mutableMapOf<GameSessionId, Session>()

    private val services = services.toMap()
    private val retiring = mutableMapOf<ExtensionId, Registration>()
    private val lifecycle = Mutex()
    private val lock = Any()

    private class Publication(
        val revision: Long = 0,
        val entries: Map<ExtensionId, Registration> = emptyMap()
    ) {

        val owners = buildMap {
            for (entry in this@Publication.entries.values) {
                for (id in entry.modes.keys)
                    check(put(id, entry) == null) { "Duplicate mode: $id" }
            }
        }

        val handlers = buildMap {
            for (entry in this@Publication.entries.values) {
                for (type in entry.handlers.keys)
                    check(put(type, entry) == null) { "Duplicate handler: ${type.name}" }
            }
        }

        val playerModes = buildSet {
            for ((id, owner) in owners)
                if (owner.modes[id] is SessionPlayerModes.Definition<*>) add(id)
        }

    }

    @Volatile
    private var publication = Publication()

    val revision: Long
        get() = publication.revision

    fun definition(owner: ExtensionId): ExtensionDefinition? =
        publication.entries[owner]?.definition

    val playerModes: Set<GameModeId>
        get() = publication.playerModes

    fun mode(id: GameModeId): GameModeDefinition<*>? =
        publication.owners[id]?.modes?.get(id)

    fun service(type: Class<*>): Any? =
        services[type]
            ?: publication.entries.values.firstNotNullOfOrNull { it.services[type] }

    fun reserved(owner: ExtensionId) =
        owner in publication.entries || owner in retiring

    suspend fun activate(descriptor: Descriptor, extension: ICiaExtension) =
        activate(listOf(descriptor to extension))

    suspend fun activate(
        providers: List<Pair<Descriptor, ICiaExtension>>,
        host: ExtensionHost? = null,
        source: (ExtensionId) -> ExtensionSource = { error("Missing extension source") },
    ) =
        lifecycle.withLock {
            if (providers.isEmpty()) {
                host?.prepare(emptyMap())
                return@withLock
            }

            val active = publication.entries
            val owners = active.values + retiring.values
            val namespaces = owners.mapTo(mutableSetOf()) { it.namespace() }
            val occupied = owners.flatMapTo(mutableSetOf()) { it.handlers.keys }
            val staged = linkedMapOf<ExtensionId, Registration>()
            val provided = mutableMapOf<Class<*>, Any>()
            try {
                for ((descriptor, extension) in providers) {
                    currentCoroutineContext().ensureActive()
                    require(descriptor.apiVersion == Descriptor.CURRENT_API_VERSION)
                    require(descriptor.mainClass == extension.javaClass.name)
                    require(!reserved(descriptor.id) && descriptor.id !in staged)
                    require(namespaces.add(descriptor.namespace))
                    require(descriptor.required.all { it in active || it in staged }) {
                        "Missing required dependencies"
                    }
                    val folder = withContext(fileContext) {
                        dataDirectory.resolve(descriptor.id.value).createDirectories()
                    }
                    val data = connections.scope(descriptor.namespace)
                    val entry = Registration(descriptor, extension, folder, data, ::service)
                    entry.own(data)
                    staged[descriptor.id] = entry
                    if (host != null) entry.platform = host.bind(source(descriptor.id), entry)
                    entry.load(occupied, provided.toMap())
                    occupied += entry.handlers.keys
                    provided += entry.services
                }
                host?.prepare(staged.mapValues { it.value.definition })
                provided.clear()
                staged.values.forEach {
                    currentCoroutineContext().ensureActive()
                    it.enable(provided.toMap())
                    provided += it.services
                }
                staged.values.forEach {
                    currentCoroutineContext().ensureActive()
                    it.startTasks()
                }
                currentCoroutineContext().ensureActive()
                synchronized(lock) {
                    publication = Publication(publication.revision + 1, active + staged)
                    staged.values.forEach { it.dependencies = emptyMap() }
                }
            } catch (failure: Throwable) {
                withContext(NonCancellable) {
                    retiring += staged
                    staged.values.forEach(Registration::retire)
                    for (entry in staged.values.toList().asReversed()) {
                        try {
                            finish(entry)
                        } catch (cleanup: Throwable) {
                            if (failure !== cleanup) failure.addSuppressed(cleanup)
                            if (entry.owner() in retiring) break
                        }
                    }
                }
                throw failure
            }
        }

    private fun release(entry: Registration) {
        synchronized(lock) {
            entry.release()
        }
    }

    fun publish(event: Any) {
        val entries = synchronized(lock) {
            publication.entries.values
                    .filter { event.javaClass in it.listeners }
                    .onEach { it.acquire() }
        }
        try {
            entries.forEach { entry ->
                entry.owned {
                    entry.listeners.getValue(event.javaClass).forEach { it(event) }
                }
            }
        } finally {
            entries.forEach(::release)
        }
    }

    override suspend fun starting(context: Creation, initial: GameSnapshot) {
        synchronized(lock) {
            val entry = publication.owners.getValue(context.mode)
            check(context.session !in sessions)
            entry.acquire()
            sessions[context.session] = Session(entry)
        }
    }

    suspend fun step(game: RunningSession): Receipt? {
        val session = synchronized(lock) { sessions[game.context.session] } ?: return null
        return session.clock.withLock {
            val view = game.snapshot() as? RosterView<*> ?: return null
            val input = synchronized(session) {
                if (session.closed) return null
                session.pendingStep ?: session.capture(view).also { session.pendingStep = it }
            }
            val receipt = game.send(input)
            if (receipt.outcome != Outcome.BUSY) session.pendingStep = null
            receipt
        }
    }

    private fun Session.capture(view: RosterView<*>): Envelope {
        val observer = owner.definition.tickObserver
        val observation = observer?.let { owner.owned { it.capture(view) } }
        return Envelope(
            CommandId(UUID.randomUUID()), view.session(), view.revision(),
            view.phase(), null, LogicalStep(observation),
        )
    }

    override suspend fun ending(
        context: Creation,
        last: GameSnapshot,
        reason: String,
        failure: Throwable?,
    ) {
        val session = synchronized(lock) { sessions.remove(context.session) } ?: return
        val owner = session.owner
        synchronized(session) { session.closed = true }
        try {
            session.effects.joinAll()
            val cleanup = owner.definition.sessionCleanup ?: return
            owner.owned { cleanup.release(context, last) }.await()
        } finally {
            release(owner)
        }
    }

    override suspend fun dispatch(id: EffectId, effect: GameEffect): GameCommand? {
        val type = effect.javaClass
        val result = CompletableDeferred<GameCommand?>()
        val entry = synchronized(lock) {
            val owner = publication.handlers[type]
                ?: error("No active handler for ${type.name}")
            owner.acquire()
            sessions[id.session]?.effects?.add(result)
            owner
        }

        result.invokeOnCompletion {
            synchronized(lock) { sessions[id.session]?.effects?.remove(result) }
            release(entry)
        }
        entry.dispatch(id, effect, result)
        return result.await()
    }

    suspend fun unload(
        owner: ExtensionId,
        stopMode: suspend (GameModeId) -> Unit = {}
    ) =
        lifecycle.withLock {
            val entry = retiring[owner] ?: synchronized(lock) {
                val active = publication.entries
                val current = active[owner] ?: return@withLock
                retiring[owner] = current
                publication = Publication(publication.revision + 1, active - owner)
                current.retire()
                current
            }
            finish(entry, stopMode)
        }

    private suspend fun finish(
        entry: Registration,
        stopMode: suspend (GameModeId) -> Unit = {}
    ) {
        if (entry.modes.isNotEmpty()) {
            withTimeout(10.seconds) { entry.modes.keys.forEach { stopMode(it) } }
        }
        withTimeout(10.seconds) {
            entry.cancelTasks()
            entry.drained.await()
        }
        try {
            entry.close()
        } finally {
            retiring.remove(entry.owner())
        }
    }

}
