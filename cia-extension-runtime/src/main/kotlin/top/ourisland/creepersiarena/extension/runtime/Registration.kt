package top.ourisland.creepersiarena.extension.runtime

import top.ourisland.creepersiarena.extension.api.*
import top.ourisland.creepersiarena.game.api.*
import top.ourisland.creepersiarena.game.runtime.GameEffectDispatcher
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeout

internal class ExtensionRegistry(
    services: Map<Class<*>, Any> = emptyMap(),
) : GameEffectDispatcher {

    private val services = services.toMap()
    private val retiring = mutableMapOf<ExtensionId, Registration>()

    private val lifecycle = Mutex()
    private val lock = Any()

    @Volatile
    private var active = emptyMap<ExtensionId, Registration>()

    fun definition(owner: ExtensionId): ExtensionDefinition? =
        active[owner]?.definition

    suspend fun activate(descriptor: Descriptor, extension: ICiaExtension) = lifecycle.withLock {
        require(descriptor.apiVersion == 2 && descriptor.mainClass == extension.javaClass.name)
        require(descriptor.id !in active && descriptor.id !in retiring)
        val owners = active.values + retiring.values
        require(owners.none { it.namespace() == descriptor.namespace })

        val entry = Registration(descriptor, extension, services)
        try {
            entry.enable(owners.flatMapTo(mutableSetOf()) { it.handlers.keys })
            synchronized(lock) { active = active + (descriptor.id to entry) }
        } catch (failure: Throwable) {
            entry.close(failure)
            throw failure
        }
    }

    override suspend fun dispatch(id: EffectId, effect: GameEffect): GameCommand? {
        val type = effect.javaClass
        val (entry, binding) = synchronized(lock) {
            val entry = active.values.singleOrNull { type in it.handlers }
                ?: error("No active handler for ${type.name}")
            entry.pending++
            entry to entry.handlers.getValue(type)
        }

        val result = CompletableDeferred<GameCommand?>()
        result.invokeOnCompletion {
            val drained = synchronized(lock) { --entry.pending == 0 && entry.retired }
            if (drained) entry.drained.complete(Unit)
        }
        try {
            entry.owned { binding.execute(id, effect) }.whenComplete { command, error ->
                if (error == null) result.complete(command) else result.completeExceptionally(error)
            }
        } catch (error: Throwable) {
            result.completeExceptionally(error)
        }

        return result.await()
    }

    suspend fun unload(owner: ExtensionId) = lifecycle.withLock {
        val entry = retiring[owner] ?: synchronized(lock) {
            val current = active[owner] ?: return@withLock
            retiring[owner] = current
            active = active - owner
            current.retired = true
            if (current.pending == 0) current.drained.complete(Unit)
            current
        }

        withTimeout(10_000) { entry.drained.await() }
        entry.close()
        retiring.remove(owner)
        Unit
    }

}

private class Registration(
    private val descriptor: Descriptor,
    private val extension: ICiaExtension,
    private val services: Map<Class<*>, Any>,
) : ExtensionContext {

    private val resources = ArrayDeque<AutoCloseable>()
    private val loader = extension.javaClass.classLoader
    private var enabling = false
    private var acceptingResources = true
    val drained = CompletableDeferred<Unit>()
    var pending = 0
    var retired = false
    lateinit var definition: ExtensionDefinition
        private set
    lateinit var handlers: Map<Class<out GameEffect>, EffectBinding<*>>
        private set

    override fun owner() =
        descriptor.id

    override fun namespace() =
        descriptor.namespace

    override fun descriptor() =
        descriptor

    override fun <T : Any> service(type: Class<T>): T? =
        services[type]?.let(type::cast)

    @Synchronized
    override fun own(resource: AutoCloseable) {
        check(acceptingResources)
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

    fun enable(occupied: Set<Class<out GameEffect>>) {
        definition = owned { extension.onLoad(this) }
        val modes = definition.modes.map { it.id().key }
        val skills = definition.skills.map { it.id }
        for (ids in listOf(modes, skills)) {
            require(ids.all { it.namespace == namespace() })
            require(ids.distinct().size == ids.size)
        }

        handlers = definition.effects.associateBy { it.type }
        require(handlers.size == definition.effects.size)
        require(handlers.keys.all { it.classLoader === loader && it !in occupied })
        enabling = true
        owned { extension.onEnable(this) }
        synchronized(this) { acceptingResources = false }
    }

    fun close(cause: Throwable? = null) {
        synchronized(this) { acceptingResources = false }
        var failure = cause

        fun release(action: () -> Unit) {
            try {
                owned(action)
            } catch (error: Throwable) {
                val first = failure
                if (first == null) {
                    failure = error
                } else if (first !== error) {
                    first.addSuppressed(error)
                }
            }
        }

        if (enabling) release { extension.onDisable(this) }
        while (resources.isNotEmpty()) release(resources.removeFirst()::close)
        if (cause == null) failure?.let { throw it }
    }

}
