package top.ourisland.creepersiarena.game.api

import top.ourisland.creepersiarena.api.identity.CiaKeySyntax
import java.util.*
import java.util.concurrent.CompletionStage
import java.util.function.Consumer

@JvmRecord
data class GameSessionId(val value: UUID)

@JvmRecord
data class PlayerId(val value: UUID)

@JvmRecord
data class PhaseInstanceId(val value: UUID)

@JvmRecord
data class CommandId(val value: UUID)

@JvmRecord
data class ArenaId(val value: String) {

    init {
        require(pattern.matches(value)) { "Invalid arena id: $value" }
    }

    override fun toString() = value

    private companion object {

        val pattern = Regex("[a-z0-9][a-z0-9_-]*")

    }

}

@JvmRecord
data class Namespace(val value: String) {

    init {
        CiaKeySyntax.requireNamespace(value)
    }

    override fun toString() = value

    companion object {

        @JvmField
        val CORE = Namespace("core")

    }

}

@JvmRecord
data class ContentId(val namespace: Namespace, val path: String) {

    init {
        CiaKeySyntax.requirePath(path)
    }

    fun asString() = "$namespace:$path"

    override fun toString() = asString()

    companion object {

        @JvmStatic
        fun parse(raw: String): ContentId {
            val parsed = CiaKeySyntax.parse(raw)
            return ContentId(Namespace(parsed.namespace), parsed.path)
        }

    }

}

@JvmRecord
data class Participation(
    val player: PlayerId,
    val connection: UUID,
    val generation: UUID
)

@JvmRecord
data class GameTicks(val value: Long) {

    init {
        require(value >= 0)
    }

}

@JvmRecord
data class GameSeconds(val value: Long) {

    init {
        require(value >= 0)
    }

}

enum class PlayerState {

    HUB,
    IN_GAME,
    RESPAWN,
    SPECTATE;

    val isLobbyState: Boolean get() = this == HUB || this == RESPAWN

}

enum class Lifecycle {

    CREATED,
    STARTING,
    ACTIVE,
    FAILED,
    ENDING,
    ENDED

}

enum class Outcome {

    ACCEPTED,
    REJECTED,
    STALE,
    DUPLICATE,
    BUSY,
    CLOSED

}

interface GameState

interface GameCommand

interface GameEffect

/** Deliver to this participation and invalidate the work when the recipient leaves. */
interface RecipientEffect : GameEffect {

    val recipient: Participation

}

/** May run beside other participants' work. Requires a participation on the source command. */
interface IndependentPlayerEffect : GameEffect

/** Immutable data published as a whole. A phase ID must be unique within its session. */
interface GameSnapshot {

    fun session(): GameSessionId
    fun revision(): Long
    fun phase(): PhaseInstanceId

}

@JvmRecord
data class PlayerSnapshot(
    val participation: Participation,
    val state: PlayerState
)

interface ParticipantSnapshot : GameSnapshot {

    fun players(): Map<PlayerId, PlayerSnapshot>

}

class SessionSnapshot(
    private val session: GameSessionId,
    private val revision: Long,
    private val phase: PhaseInstanceId,
    players: Map<PlayerId, PlayerSnapshot>,
) : ParticipantSnapshot {

    @Suppress("RemoveRedundantQualifierName")
    private val roster = java.util.Map.copyOf(players)

    init {
        require(revision >= 0)
        require(roster.all { (id, player) -> id == player.participation.player })
    }

    override fun session() =
        session

    override fun revision() =
        revision

    override fun phase() =
        phase

    override fun players(): Map<PlayerId, PlayerSnapshot> =
        roster

}

@JvmRecord
data class Creation(
    val session: GameSessionId,
    val mode: GameModeId,
    val arena: ArenaId
)

@JvmRecord
data class Envelope(
    val id: CommandId,
    val session: GameSessionId,
    val observedRevision: Long,
    val phase: PhaseInstanceId?,
    val participation: Participation?,
    val command: GameCommand,
)

@JvmRecord
data class EffectId(
    val session: GameSessionId,
    val sequence: Long,
    val index: Int
)

@JvmRecord
data class Receipt(
    val outcome: Outcome,
    val revision: Long
)

class Transition<S : GameState>(
    val state: S,
    effects: List<GameEffect>,
    val accepted: Boolean
) {

    @Suppress("RemoveRedundantQualifierName")
    val effects: List<GameEffect> = java.util.List.copyOf(effects)

}

interface GameModeDefinition<S : GameState> {

    fun id(): GameModeId

    fun createSession(context: Creation): GameSessionLogic<S>

}

/** Revalidate the input against state even if the caller observed an older revision. */
interface GameSessionLogic<S : GameState> {

    fun initialState(): S

    fun reduce(state: S, input: Envelope): Transition<S>

    fun snapshot(state: S, revision: Long): GameSnapshot

}

interface GameSession {

    fun snapshot(): GameSnapshot

    /** Completes when the actor decides the command. Cancellation only detaches the caller. */
    fun submit(input: Envelope): CompletionStage<Receipt>

    fun observe(listener: Consumer<GameSnapshot>): AutoCloseable

}

fun interface ServerTickSource {

    fun repeatTicks(
        initial: Long,
        period: Long,
        action: Runnable
    ): AutoCloseable

}

interface GameClock {

    fun now(): GameTicks

    fun deadlineAfter(duration: GameSeconds): GameTicks

    fun await(duration: GameSeconds): CompletionStage<Void>

    fun awaitUntil(deadline: GameTicks): CompletionStage<Void>

    fun every(period: GameSeconds, listener: Consumer<GameTicks>): AutoCloseable

}
