package top.ourisland.creepersiarena.kotlin.api

import top.ourisland.creepersiarena.game.api.Envelope
import top.ourisland.creepersiarena.game.api.GameSession
import top.ourisland.creepersiarena.game.api.GameSnapshot
import top.ourisland.creepersiarena.game.api.Receipt
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.future.await

suspend fun GameSession.send(input: Envelope): Receipt =
    submit(input).await()

fun GameSession.snapshots(): Flow<GameSnapshot> =
    callbackFlow {
        val handle = observe { trySend(it) }
        awaitClose { handle.close() }
    }.conflate()
