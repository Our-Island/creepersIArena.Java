package top.ourisland.creepersiarena.extension.runtime

import top.ourisland.creepersiarena.extension.api.*
import top.ourisland.creepersiarena.game.api.*
import top.ourisland.creepersiarena.game.api.player.SessionData
import java.io.InputStream
import java.nio.file.Path
import java.util.function.Consumer
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.awaitAll

internal class Registration(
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
    private var pending = 0
    private var retired = false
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

    fun dispatch(
        id: EffectId,
        effect: GameEffect,
        result: CompletableDeferred<GameCommand?>
    ) {
        try {
            owned { handlers.getValue(effect.javaClass).execute(id, effect) }
                    .whenComplete { command, error ->
                        if (error == null) result.complete(command)
                        else result.completeExceptionally(error)
                    }
        } catch (error: Throwable) {
            result.completeExceptionally(error)
        }
    }

    fun load(
        occupied: Set<Class<out GameEffect>>,
        previous: Map<Class<*>, Any>
    ) =
        owned {
            dependencies = previous
            definition = extension.onLoad(this)
            definition.validate(
                descriptor,
                loader,
                occupied,
                {
                    when (loader) {
                        is CiaExtensionClassLoader -> loader.findResource(it) != null
                        else -> loader.getResource(it) != null
                    }
                },
                errors
            )
            modes = definition.modes.associateBy { it.id() }
            handlers = definition.effects.associateBy { it.type }
        }

    fun enable(previous: Map<Class<*>, Any>) =
        owned {
            dependencies = previous
            require(services.keys.none { it in previous }) { "Duplicate service for ${owner().value}" }
            enabling = true
            extension.onEnable(this)
            synchronized(this) {
                accepting = false
                require(errors.isEmpty()) { errors.sorted().joinToString("\n") }
            }
        }

    suspend fun startTasks() =
        tasks.forEach { task ->
            started.addFirst(task)
            val completion = owned { task.start() }
            val done = CompletableDeferred<Throwable?>()
            completion.whenComplete { _, error -> done.complete(error) }
            if (done.isCompleted) done.await()?.let { throw it }
            stopped += done
        }

    fun acquire() {
        check(!retired)
        pending++
    }

    fun release() {
        check(pending > 0)
        if (--pending == 0 && retired) drained.complete(Unit)
    }

    fun retire() {
        retired = true
        if (pending == 0) drained.complete(Unit)
    }

    private fun cleanup(action: () -> Unit) {
        try {
            owned(action)
        } catch (error: Throwable) {
            recordFailure(error)
        }
    }

    private fun recordFailure(error: Throwable) {
        val first = failure
        when {
            first == null -> failure = error
            first !== error -> first.addSuppressed(error)
        }
    }

    suspend fun cancelTasks() {
        while (started.isNotEmpty())
            cleanup(started.removeFirst()::cancel)
        val failures = stopped.awaitAll().filterNotNull()
        stopped.clear()
        failures
                .filterNot { it is CancellationException }
                .forEach(::recordFailure)
    }

    fun close() {
        synchronized(this) { accepting = false }
        if (enabling) {
            cleanup { extension.onDisable(this) }
        }
        while (resources.isNotEmpty()) {
            cleanup(resources.removeFirst()::close)
        }
        failure?.let { throw it }
    }

}
