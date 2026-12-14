package top.ourisland.creepersiarena.extension.runtime

import top.ourisland.creepersiarena.extension.api.*
import top.ourisland.creepersiarena.game.api.*
import top.ourisland.creepersiarena.game.api.player.RosterView
import top.ourisland.creepersiarena.game.api.player.SessionData
import top.ourisland.creepersiarena.game.runtime.GameEffectDispatcher
import top.ourisland.creepersiarena.game.runtime.RunningSession
import top.ourisland.creepersiarena.game.runtime.SessionHooks
import top.ourisland.creepersiarena.game.runtime.player.LogicalStep
import top.ourisland.creepersiarena.game.runtime.player.PlayerLifecycleManager
import top.ourisland.creepersiarena.game.runtime.player.SessionPlayerModes
import java.io.InputStream
import java.nio.file.Path
import java.util.UUID
import java.util.function.Consumer
import kotlin.collections.ArrayDeque
import kotlin.coroutines.CoroutineContext
import kotlin.io.path.createDirectories
import kotlin.time.Duration.Companion.milliseconds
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

    private data class Publication(
        val revision: Long = 0,
        val entries: Map<ExtensionId, Registration> = emptyMap()
    ) {

        val owners = buildMap {
            for (entry in this@Publication.entries.values) {
                for (id in entry.modes.keys)
                    check(put(id, entry) == null) { "Duplicate mode: $id" }
            }
        }

        val playerModes = buildSet {
            for ((id, owner) in owners)
                if (owner.modes[id] is SessionPlayerModes.Definition<*>) add(id)
        }

    }

    @Volatile
    private var publication = Publication()

    val revision: Long get() = publication.revision

    fun definition(owner: ExtensionId): ExtensionDefinition? =
        publication.entries[owner]?.definition

    val playerModes: Set<GameModeId> get() = publication.playerModes

    fun mode(id: GameModeId): GameModeDefinition<*>? =
        publication.owners[id]?.modes?.get(id)

    fun service(type: Class<*>): Any? =
        services[type] ?: publication.entries.values.firstNotNullOfOrNull { it.services[type] }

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
            if (--entry.pending == 0 && entry.retired) entry.drained.complete(Unit)
        }
    }

    fun publish(event: Any) {
        val entries = synchronized(lock) {
            publication.entries.values.filter { event.javaClass in it.listeners }
                    .onEach { it.pending++ }
        }
        try {
            entries.forEach { entry ->
                entry.owned { entry.listeners.getValue(event.javaClass).forEach { it(event) } }
            }
        } finally {
            entries.forEach(::release)
        }
    }

    override suspend fun starting(context: Creation, initial: GameSnapshot) {
        synchronized(lock) {
            val entry = publication.owners.getValue(context.mode)
            check(context.session !in sessions)
            entry.pending++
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
            val owner = publication.entries.values.singleOrNull { type in it.handlers }
                ?: error("No active handler for ${type.name}")
            owner.pending++
            sessions[id.session]?.effects?.add(result)
            owner
        }

        result.invokeOnCompletion {
            synchronized(lock) { sessions[id.session]?.effects?.remove(result) }
            release(entry)
        }
        try {
            entry.owned { entry.handlers.getValue(type).execute(id, effect) }
                    .whenComplete { command, error ->
                        if (error == null) result.complete(command)
                        else result.completeExceptionally(error)
                    }
        } catch (error: Throwable) {
            result.completeExceptionally(error)
        }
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
        withTimeout(10_000.milliseconds) {
            entry.modes.keys.forEach { stopMode(it) }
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

private class Registration(
    private val descriptor: Descriptor,
    private val extension: ICiaExtension,
    private val folder: Path,
    private val data: SessionData,
    private val lookup: (Class<*>) -> Any?,
) : ExtensionContext {

    private val resources = ArrayDeque<AutoCloseable>()
    private val loader = extension.javaClass.classLoader
    private val errors = mutableListOf<String>()
    private val tasks = mutableListOf<ExtensionTask>()
    private val started = ArrayDeque<ExtensionTask>()
    private val stopped = mutableListOf<CompletableDeferred<Throwable?>>()
    private var enabling = false
    private var accepting = true
    private var failure: Throwable? = null

    @Volatile
    var dependencies = emptyMap<Class<*>, Any>()
    var platform: (Class<*>) -> Any? = { null }

    val services = mutableMapOf<Class<*>, Any>()
    val listeners = mutableMapOf<Class<*>, MutableList<(Any) -> Unit>>()
    val drained = CompletableDeferred<Unit>()
    var pending = 0
    var retired = false
    lateinit var definition: ExtensionDefinition
        private set
    var modes = emptyMap<GameModeId, GameModeDefinition<*>>()
        private set
    var handlers = emptyMap<Class<out GameEffect>, EffectBinding<*>>()
        private set

    override fun owner() =
        descriptor.id

    override fun namespace() =
        descriptor.namespace

    override fun descriptor() =
        descriptor

    override fun dataFolder() =
        folder

    override fun openResource(path: String): InputStream? =
        when (loader) {
            is CiaExtensionClassLoader -> loader.openLocalResource(path)
            else -> loader.getResourceAsStream(path)
        }

    override fun <T : Any> service(type: Class<T>): T? =
        when (type) {
            SessionData::class.java -> type.cast(data)
            else -> (platform(type) ?: dependencies[type] ?: lookup(type))?.let(type::cast)
        }

    @Synchronized
    override fun <T : Any> provide(type: Class<T>, service: T) {
        check(accepting)
        if (!type.isInstance(service) || service(type) != null ||
            services.putIfAbsent(type, service) != null
        ) errors += "services/${type.name}: duplicate or invalid registration"
    }

    @Synchronized
    override fun <T : Any> listen(type: Class<T>, listener: Consumer<T>) {
        check(accepting)
        listeners.getOrPut(type) { mutableListOf() } += { listener.accept(type.cast(it)) }
    }

    @Synchronized
    override fun task(task: ExtensionTask) {
        check(accepting)
        tasks += task
    }

    @Synchronized
    override fun own(resource: AutoCloseable) {
        check(accepting)
        resources.addFirst(resource)
    }

    fun <T> owned(action: () -> T): T {
        val thread = Thread.currentThread()
        val previous = thread.contextClassLoader
        thread.contextClassLoader = loader
        return try {
            action()
        } finally {
            thread.contextClassLoader = previous
        }
    }

    fun load(occupied: Set<Class<out GameEffect>>, previous: Map<Class<*>, Any>) = owned {
        dependencies = previous
        definition = extension.onLoad(this)
        definition.validate(descriptor, loader, occupied, { path ->
            if (loader is CiaExtensionClassLoader) loader.findResource(path) != null
            else loader.getResource(path) != null
        }, errors)
        modes = definition.modes.associateBy { it.id() }
        handlers = definition.effects.associateBy { it.type }
    }

    fun enable(previous: Map<Class<*>, Any>) = owned {
        dependencies = previous
        require(services.keys.none { it in previous }) { "Duplicate service for ${owner().value}" }
        enabling = true
        extension.onEnable(this)
        synchronized(this) {
            accepting = false
            require(errors.isEmpty()) { errors.sorted().joinToString("\n") }
        }
    }

    suspend fun startTasks() {
        for (task in tasks) {
            started.addFirst(task)
            val completion = owned { task.start() }
            val done = CompletableDeferred<Throwable?>()
            completion.whenComplete { _, error -> done.complete(error) }
            if (done.isCompleted) done.await()?.let { throw it }
            stopped += done
        }
    }

    fun retire() {
        retired = true
        if (pending == 0) drained.complete(Unit)
    }

    private fun release(action: () -> Unit) {
        try {
            owned(action)
        } catch (error: Throwable) {
            val first = failure
            if (first == null) failure = error
            else if (first !== error) first.addSuppressed(error)
        }
    }

    suspend fun cancelTasks() {
        while (started.isNotEmpty()) release(started.removeFirst()::cancel)
        val failures = stopped.awaitAll().filterNotNull()
        stopped.clear()
        failures.forEach { error ->
            if (error !is CancellationException) {
                release { throw error }
            }
        }
    }

    fun close() {
        synchronized(this) { accepting = false }
        if (enabling) {
            release { extension.onDisable(this) }
        }
        while (resources.isNotEmpty()) {
            release(resources.removeFirst()::close)
        }
        failure?.let { throw it }
    }

}
