package top.ourisland.creepersiarena.paper.api

import top.ourisland.creepersiarena.game.api.Envelope
import top.ourisland.creepersiarena.game.api.GameSnapshot
import java.util.*
import java.util.concurrent.CompletionStage

@JvmRecord
data class RegionTarget(
    val world: UUID,
    val chunkX: Int,
    val chunkZ: Int
)

enum class TaskResult {

    COMPLETED,
    RETIRED,
    CANCELLED,
    REJECTED

}

interface Task : AutoCloseable {

    override fun close()

    fun completion(): CompletionStage<TaskResult>

}

interface Scheduler {

    fun global(delayTicks: Long, action: Runnable): Task

    fun region(
        target: RegionTarget,
        delayTicks: Long,
        action: Runnable
    ): Task

    fun entity(id: UUID, delayTicks: Long, action: Runnable): Task

    fun async(action: Runnable): Task

}

enum class Disposition {

    UNCHANGED,
    CANCEL

}

@JvmRecord
data class Decision(
    val disposition: Disposition,
    val command: Envelope?
)

fun interface DecisionPolicy<F> {

    fun decide(snapshot: GameSnapshot, facts: F): Decision

}
