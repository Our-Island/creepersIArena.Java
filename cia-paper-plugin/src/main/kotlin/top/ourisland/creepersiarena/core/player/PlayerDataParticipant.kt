package top.ourisland.creepersiarena.core.player

import java.util.*

interface PlayerDataParticipant {

    fun load(playerId: UUID) =
        Unit

    fun unload(playerId: UUID) =
        Unit

    fun flushAll() =
        Unit

}
