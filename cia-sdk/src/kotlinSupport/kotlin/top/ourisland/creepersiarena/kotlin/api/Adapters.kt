package top.ourisland.creepersiarena.kotlin.api

import top.ourisland.creepersiarena.game.api.*
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.future.await

suspend fun GameSession.send(input: Envelope): Receipt = submit(input).await()

fun GameSession.snapshots(): Flow<GameSnapshot> =
    callbackFlow {
        val handle = observe { trySend(it) }
        awaitClose { handle.close() }
    }.conflate()

@JvmInline
value class GameDeadline(val tick: GameTicks)

fun GameClock.deadline(duration: GameSeconds) =
    GameDeadline(deadlineAfter(duration))

suspend fun GameClock.waitFor(duration: GameSeconds) {
    await(duration).await()
}

suspend fun GameClock.waitUntil(deadline: GameDeadline) {
    awaitUntil(deadline.tick).await()
}

fun GameClock.pulses(period: GameSeconds): Flow<GameTicks> =
    flow {
        require(period.value > 0)
        val interval = Math.multiplyExact(period.value, 20L)
        var next = deadlineAfter(period)

        while (true) {
            awaitUntil(next).await()
            emit(next)
            next = GameTicks(Math.addExact(next.value, interval))
        }
    }
