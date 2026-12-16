package top.ourisland.creepersiarena.extension.runtime

import org.slf4j.Logger
import top.ourisland.creepersiarena.api.identity.RegistrationOwner
import top.ourisland.creepersiarena.core.extension.loading.ExtensionCandidate
import top.ourisland.creepersiarena.core.extension.loading.ExtensionDiscovery
import top.ourisland.creepersiarena.core.identity.NamespaceRegistry
import top.ourisland.creepersiarena.extension.api.*
import top.ourisland.creepersiarena.game.api.ArenaId
import top.ourisland.creepersiarena.game.api.GameModeId
import top.ourisland.creepersiarena.game.api.GameSessionId
import top.ourisland.creepersiarena.game.api.Receipt
import top.ourisland.creepersiarena.game.api.player.ActiveRoster
import top.ourisland.creepersiarena.game.api.player.PlayerModes
import top.ourisland.creepersiarena.game.api.player.RosterView
import top.ourisland.creepersiarena.game.runtime.GameDefinitionRegistry
import top.ourisland.creepersiarena.game.runtime.GameEffectDispatcher
import top.ourisland.creepersiarena.game.runtime.GameSessionManager
import top.ourisland.creepersiarena.game.runtime.player.*
import java.nio.file.Path
import java.util.*
import kotlin.coroutines.CoroutineContext
import kotlin.io.path.createDirectories
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class ExtensionSource internal constructor(
    val descriptor: Descriptor,
    val owner: RegistrationOwner,
    val jar: Path,
    val loader: ClassLoader,
)

interface ExtensionHost {

    fun bind(
        source: ExtensionSource,
        context: ExtensionContext
    ): (Class<*>) -> Any?

    fun prepare(definitions: Map<ExtensionId, ExtensionDefinition>)

}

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
    private val host: ExtensionHost? = null,
    private val fileContext: CoroutineContext = Dispatchers.IO,
    hub: suspend (HubArrival) -> Unit = { error("Hub presentation unavailable") },
    private val disabledModes: () -> Set<GameModeId> = { emptySet() },
) {

    private val discovery = ExtensionDiscovery(Descriptor.CURRENT_API_VERSION, runtimeVersion)
    private val registry = ExtensionRegistry(
        dataDirectory,
        when (playerEffects) {
            null -> services
            else -> services + mapOf(
                PlayerModes::class.java to SessionPlayerModes(connections),
                ActiveRoster::class.java to ActiveRoster(::roster),
            )
        },
        fileContext,
        connections,
    )
    private val lifecycle = Mutex()
    private val loaded = linkedMapOf<ExtensionId, Loaded>()
    private var closed = false

    val revision: Long get() = registry.revision
    val playerModes: Set<GameModeId> get() = registry.playerModes - disabledModes()

    val sessions = GameSessionManager(
        parent,
        GameDefinitionRegistry {
            when (it) {
                in disabledModes() -> null
                else -> registry.mode(it)
            }
        },
        arenas,
        { id, effect ->
            when (effect) {
                is DeathResult, is PlayerEffect ->
                    checkNotNull(playerEffects) { "Player presentation unavailable" }
                            .dispatch(id, effect)

                else -> registry.dispatch(id, effect)
            }
        },
        logger,
        hooks = registry,
    )

    private fun roster(): RosterView<*>? =
        sessions.active()?.snapshot() as? RosterView<*>

    val coordinator = GameCoordinator(connections, sessions, hub)

    suspend fun step(expected: GameSessionId? = sessions.active()?.context?.session): Receipt? {
        val session = sessions.active() ?: return null
        if (session.context.session != expected) return null
        return registry.step(session)
    }

    fun definition(owner: ExtensionId) =
        registry.definition(owner)

    fun <T : Any> service(type: Class<T>): T? =
        registry.service(type)?.let(type::cast)

    fun publish(event: Any) =
        registry.publish(event)

    suspend fun load(directory: Path): List<Descriptor> =
        lifecycle.withLock {
            check(!closed && loaded.isEmpty()) { "Unload previous extensions before loading" }
            val candidates = withContext(fileContext) {
                discovery.scan(directory.createDirectories())
            }
            val claimed = mutableListOf<ExtensionCandidate>()
            try {
                candidates.forEach {
                    namespaces.claim(it.owner)
                    claimed += it
                }
                val providers = candidates.map {
                    currentCoroutineContext().ensureActive()
                    val descriptor = it.descriptor
                    val loader = CiaExtensionClassLoader(
                        arrayOf(it.jarPath.toUri().toURL()),
                        javaClass.classLoader
                    )
                    loaded[descriptor.id] = Loaded(it, loader)
                    descriptor to loader.provider(descriptor)
                }
                registry.activate(providers, host) { id ->
                    val (candidate, loader) = loaded.getValue(id)
                    ExtensionSource(
                        candidate.descriptor,
                        candidate.owner,
                        candidate.jarPath,
                        loader
                    )
                }
                loaded.values.map { it.candidate.descriptor }
            } catch (failure: Throwable) {
                withContext(NonCancellable) {
                    try {
                        unloadAll()
                    } catch (cleanup: Throwable) {
                        if (cleanup !== failure) failure.addSuppressed(cleanup)
                    }
                    claimed.forEach { candidate ->
                        if (loaded.values.none { it.candidate === candidate })
                            namespaces.release(candidate.owner)
                    }
                }
                throw failure
            }
        }

    suspend fun unload(owner: ExtensionId) =
        lifecycle.withLock {
            unloadOne(owner)
        }

    suspend fun close(beforeUnload: () -> Unit = {}) {
        lifecycle.withLock {
            closed = true
            var primary: Throwable? = null
            suspend fun release(action: suspend () -> Unit) {
                try {
                    action()
                } catch (error: Throwable) {
                    val first = primary
                    if (first == null) primary = error
                    else if (first !== error) first.addSuppressed(error)
                }
            }

            release { withTimeout(10.seconds) { coordinator.stopSessions() } }
            release { beforeUnload() }
            release { unloadAll() }
            release {
                check(loaded.isEmpty()) {
                    "Extensions still loaded: ${loaded.keys.joinToString { it.value }}"
                }
                connections.close()
            }
            primary?.let { throw it }
        }
    }

    private suspend fun unloadAll() {
        var failure: Throwable? = null
        loaded.keys.toList().asReversed().forEach {
            try {
                unloadOne(it)
            } catch (error: Throwable) {
                val first = failure
                if (first == null) failure = error
                else if (first !== error) first.addSuppressed(error)
            }
        }
        failure?.let { throw it }
    }

    private suspend fun unloadOne(owner: ExtensionId) {
        val entry = loaded[owner] ?: return
        check(loaded.values.none { owner in it.candidate.descriptor.required }) {
            "A loaded extension requires ${owner.value}"
        }
        try {
            registry.unload(owner) { sessions.unregister(it) }
        } finally {
            if (!registry.reserved(owner)) {
                withContext(fileContext) {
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
    )

}

private fun CiaExtensionClassLoader.provider(descriptor: Descriptor): ICiaExtension {
    val type = ICiaExtension::class.java
    val path = "META-INF/services/${type.name}"
    val entries = requireNotNull(openLocalResource(path)) { "Missing $path" }
            .bufferedReader()
            .useLines { lines ->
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
        provider.type().classLoader === this && provider.type().name == descriptor.mainClass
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
