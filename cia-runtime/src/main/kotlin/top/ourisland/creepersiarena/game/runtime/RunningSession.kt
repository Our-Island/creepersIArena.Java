package top.ourisland.creepersiarena.game.runtime

import top.ourisland.creepersiarena.game.api.*
import java.util.*

interface RunningSession : GameSession {

    val context: Creation

    /** Capture the current phase once. Keep this envelope when delaying or retrying a request. */
    fun prepare(
        command: GameCommand,
        participant: Participation? = null
    ): Envelope {
        val view = snapshot()
        return Envelope(
            CommandId(UUID.randomUUID()),
            view.session(),
            view.revision(),
            view.phase(),
            participant,
            command
        )
    }

    suspend fun send(
        command: GameCommand,
        participant: Participation? = null
    ): Receipt =
        send(prepare(command, participant))

    suspend fun send(input: Envelope): Receipt

}
