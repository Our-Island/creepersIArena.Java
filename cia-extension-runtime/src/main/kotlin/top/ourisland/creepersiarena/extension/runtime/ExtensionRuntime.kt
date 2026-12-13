package top.ourisland.creepersiarena.extension.runtime

import org.slf4j.Logger
import top.ourisland.creepersiarena.core.extension.loading.ExtensionCandidate
import top.ourisland.creepersiarena.core.extension.loading.ExtensionDiscovery
import top.ourisland.creepersiarena.core.identity.NamespaceRegistry
import top.ourisland.creepersiarena.extension.api.Descriptor
import top.ourisland.creepersiarena.extension.api.ExtensionId
import top.ourisland.creepersiarena.extension.api.ICiaExtension
import top.ourisland.creepersiarena.extension.api.LoadOrder
import top.ourisland.creepersiarena.game.api.ArenaId
import top.ourisland.creepersiarena.game.api.GameModeId
import top.ourisland.creepersiarena.game.api.Namespace
import top.ourisland.creepersiarena.game.api.player.PlayerModes
import top.ourisland.creepersiarena.game.runtime.GameDefinitionRegistry
import top.ourisland.creepersiarena.game.runtime.GameEffectDispatcher
import top.ourisland.creepersiarena.game.runtime.GameSessionManager
import top.ourisland.creepersiarena.game.runtime.player.DeathResult
import top.ourisland.creepersiarena.game.runtime.player.PlayerEffect
import top.ourisland.creepersiarena.game.runtime.player.PlayerLifecycleManager
import top.ourisland.creepersiarena.game.runtime.player.SessionPlayerModes
import java.nio.file.Path
import java.util.*
import kotlin.io.path.createDirectories
import kotlinx.coroutines.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class ExtensionRuntime(
    parent: CoroutineScope,
    runtimeVersion: String,
    logger: Logger,
    arenas: (GameModeId) -> List<ArenaId>,
    dataDirectory: Path,
    services: Map<Class<*>, Any> = emptyMap(),
    private val namespaces: NamespaceRegistry = NamespaceRegistry(),
    val connections: PlayerLifecycleManager = PlayerLifecycleManager(),
    playerEffects: GameEffectDispatcher? = null,
) {

    private val discovery = ExtensionDiscovery(2, runtimeVersion)
    private val registry = ExtensionRegistry(
        dataDirectory,
        if (playerEffects == null) services
        else services + (PlayerModes::class.java to SessionPlayerModes(connections))
    )
    private val lifecycle = Mutex()
    private val loaded = linkedMapOf<ExtensionId, Loaded>()
    private var closed = false

    val revision: Long get() = registry.revision
    val sessions = GameSessionManager(
        parent,
        GameDefinitionRegistry(registry::mode),
        arenas,
        { id, effect ->
            when (effect) {
                is DeathResult, is PlayerEffect ->
                    checkNotNull(playerEffects) { "Player presentation unavailable" }
                            .dispatch(id, effect)

                else -> registry.dispatch(id, effect)
            }
        },
        logger
    )

    fun definition(owner: ExtensionId) = registry.definition(owner)

    fun <T : Any> service(type: Class<T>): T? = registry.service(type)?.let(type::cast)

    fun publish(event: Any) = registry.publish(event)

    suspend fun load(directory: Path): List<Descriptor> = lifecycle.withLock {
        check(!closed && loaded.isEmpty()) { "Unload previous extensions before loading" }
        val candidates = withContext(Dispatchers.IO) {
            discovery.scan(directory.createDirectories())
        }
        val claimed = mutableListOf<ExtensionCandidate>()
        try {
            for (candidate in candidates) {
                namespaces.claim(candidate.owner)
                claimed += candidate
            }
            for (candidate in candidates) {
                currentCoroutineContext().ensureActive()
                val descriptor = candidate.metadata()
                val loader = CiaExtensionClassLoader(
                    arrayOf(candidate.jarPath.toUri().toURL()),
                    javaClass.classLoader
                )
                loaded[descriptor.id] = Loaded(candidate, loader, descriptor)
                val provider = loader.provider(descriptor)
                registry.activate(descriptor, provider)
            }
            loaded.values.map { it.descriptor }
        } catch (failure: Throwable) {
            withContext(NonCancellable) {
                try {
                    unloadAll()
                } catch (cleanup: Throwable) {
                    if (cleanup !== failure) failure.addSuppressed(cleanup)
                }
                for (candidate in claimed) {
                    if (loaded.values.none { it.candidate === candidate })
                        namespaces.release(candidate.owner)
                }
            }
            throw failure
        }
    }

    suspend fun unload(owner: ExtensionId) = lifecycle.withLock {
        unloadOne(owner)
    }

    suspend fun close() = lifecycle.withLock {
        closed = true
        try {
            unloadAll()
        } finally {
            if (loaded.isEmpty()) {
                try {
                    sessions.close()
                } finally {
                    connections.close()
                }
            }
        }
    }

    private suspend fun unloadAll() {
        var failure: Throwable? = null
        for (owner in loaded.keys.toList().asReversed()) {
            try {
                unloadOne(owner)
            } catch (error: Throwable) {
                val first = failure
                if (first == null) failure = error
            }
        }
        failure?.let { throw it }
    }

    private suspend fun unloadOne(owner: ExtensionId) {
        val entry = loaded[owner] ?: return
        check(loaded.values.none { owner in it.descriptor.required }) {
            "A loaded extension requires ${owner.value}"
        }
        try {
            registry.unload(owner) { sessions.unregister(it) }
        } finally {
            if (!registry.reserved(owner)) {
                withContext(Dispatchers.IO) {
                    entry.loader.close()
                }
                namespaces.release(entry.candidate.owner)
                loaded.remove(owner)
            }
        }
    }

    private data class Loaded(
        val candidate: ExtensionCandidate,
        val loader: CiaExtensionClassLoader,
        val descriptor: Descriptor
    )

}

private fun ExtensionCandidate.metadata() = Descriptor(
    ExtensionId(descriptor.id.value),
    Namespace(descriptor.namespace.value),
    descriptor.name,
    descriptor.version,
    descriptor.mainClass,
    descriptor.apiVersion,
    descriptor.ciaVersion,
    LoadOrder.valueOf(descriptor.loadOrder.name),
    descriptor.authors,
    descriptor.requiredDependencyIds().map { ExtensionId(it.value) },
    descriptor.optionalDependencyIds().map { ExtensionId(it.value) }
)

private fun CiaExtensionClassLoader.provider(descriptor: Descriptor): ICiaExtension {
    val type = ICiaExtension::class.java
    val path = "META-INF/services/${type.name}"
    val entries = requireNotNull(openLocalResource(path)) { "Missing $path" }
            .bufferedReader().useLines { lines ->
                lines
                        .map { it.substringBefore('#').trim() }
                        .filter { it.isNotEmpty() }
                        .toList()
            }
    require(entries == listOf(descriptor.mainClass)) { "Expected only ${descriptor.mainClass}" }
    val provider = ServiceLoader
            .load(type, this).stream()
            .toList()
            .single()
    require(
        provider.type().classLoader === this
                && provider.type().name == descriptor.mainClass
    )
    val thread = Thread.currentThread()
    val previous = thread.contextClassLoader
    thread.contextClassLoader = this
    return try {
        provider.get()
    } finally {
        thread.contextClassLoader = previous
    }
}
