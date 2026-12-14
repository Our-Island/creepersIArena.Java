package top.ourisland.creepersiarena.game.runtime

import org.slf4j.Logger
import top.ourisland.creepersiarena.game.api.*
import java.util.*
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicReference
import kotlinx.coroutines.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class GameDefinitionRegistry(
    private val published: (GameModeId) -> GameModeDefinition<*>? = { null }
) {

    private val definitions = ConcurrentHashMap<GameModeId, GameModeDefinition<*>>()

    fun register(definition: GameModeDefinition<*>) {
        val id = definition.id()
        require(definitions.putIfAbsent(id, definition) == null) {
            "Duplicate mode: $id"
        }
    }

    fun resolve(mode: GameModeId): GameModeDefinition<*>? =
        definitions[mode] ?: published(mode)

    internal fun remove(mode: GameModeId) =
        definitions.remove(mode)

}

class ArenaSelectionPolicy {

    private val indices = mutableMapOf<GameModeId, Int>()
    private val last = mutableMapOf<GameModeId, ArenaId>()

    fun select(mode: GameModeId, candidates: List<ArenaId>): ArenaId {
        check(candidates.isNotEmpty()) { "No arena for mode: $mode" }
        var index = (indices[mode] ?: 0) % candidates.size
        if (candidates.size > 1 && candidates[index] == last[mode])
            index = (index + 1) % candidates.size

        indices[mode] = (index + 1) % candidates.size
        return candidates[index].also { selected(mode, it) }
    }

    fun selected(mode: GameModeId, arena: ArenaId) {
        last[mode] = arena
    }

    fun forget(mode: GameModeId) {
        indices.remove(mode)
        last.remove(mode)
    }

}

fun interface GameEffectDispatcher {

    suspend fun dispatch(
        id: EffectId,
        effect: GameEffect
    ): GameCommand?

}

interface SessionHooks {

    suspend fun starting(
        context: Creation,
        initial: GameSnapshot
    ) =
        Unit

    suspend fun ending(
        context: Creation,
        last: GameSnapshot,
        reason: String,
        failure: Throwable?,
    ) =
        Unit

}

class GameSessionManager(
    private val parent: CoroutineScope,
    private val definitions: GameDefinitionRegistry,
    private val arenas: (GameModeId) -> List<ArenaId>,
    private val dispatcher: GameEffectDispatcher,
    private val logger: Logger,
    private val hooks: SessionHooks = object : SessionHooks {},
) {

    private val lock = Mutex()
    private val current = AtomicReference<GameSessionRuntime<*>?>()
    private val selection = ArenaSelectionPolicy()
    private var closed = false

    fun metrics(): MailboxMetrics? =
        current.get()?.metrics()

    fun active(): RunningSession? =
        current.get()?.takeIf { it.lifecycle == Lifecycle.ACTIVE }

    internal suspend fun deliverLifecycle(
        session: RunningSession,
        command: GameCommand
    ): Receipt {
        val runtime = checkNotNull(current.get()?.takeIf { it === session })
        return runtime.deliverLifecycle(command)
    }

    suspend fun start(
        mode: GameModeId,
        arena: ArenaId? = null,
        rotate: (suspend (Creation) -> Unit)? = null,
    ): RunningSession =
        lock.withLock {
            check(!closed) { "Session manager closed" }
            parent.ensureActive()

            val definition =
                requireNotNull(definitions.resolve(mode)) { "Mode not registered: $mode" }
            val candidates = arenas(mode).toList()
            if (arena != null) {
                require(arena in candidates) { "Arena unavailable for $mode: $arena" }
            }

            val chosen = arena ?: selection.select(mode, candidates)
            current.get()?.close("replaced")
            currentCoroutineContext().ensureActive()
            parent.ensureActive()

            val creation = Creation(GameSessionId(UUID.randomUUID()), mode, chosen)
            val runtime = create(creation, definition, rotate)

            try {
                runtime.start()
                currentCoroutineContext().ensureActive()
                parent.ensureActive()
                selection.selected(mode, chosen)
                current.set(runtime)
                runtime.onCompletion { current.compareAndSet(runtime, null) }
                runtime
            } catch (error: Throwable) {
                try {
                    withContext(NonCancellable) { runtime.close("startup failed") }
                } catch (cleanup: Throwable) {
                    if (cleanup !== error) error.addSuppressed(cleanup)
                }
                throw error
            }
        }

    private fun <S : GameState> create(
        context: Creation,
        definition: GameModeDefinition<S>,
        rotate: (suspend (Creation) -> Unit)?,
    ) =
        GameSessionRuntime(
            parent,
            context,
            definition.createSession(context),
            dispatcher,
            logger,
            hooks,
            rotate,
        )

    suspend fun end(expected: GameSessionId, reason: String) =
        lock.withLock {
            current.get()?.takeIf { it.context.session == expected }?.close(reason)
            Unit
        }

    suspend fun unregister(mode: GameModeId) =
        lock.withLock {
            current.get()?.takeIf { it.context.mode == mode }?.close("mode unloaded")
            definitions.remove(mode)
            selection.forget(mode)
        }

    suspend fun close() =
        lock.withLock {
            closed = true
            current.get()?.close("shutdown")
            Unit
        }

}
