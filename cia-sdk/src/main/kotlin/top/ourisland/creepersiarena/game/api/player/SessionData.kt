package top.ourisland.creepersiarena.game.api.player

import top.ourisland.creepersiarena.game.api.ContentId
import top.ourisland.creepersiarena.game.api.PlayerId

/** Private to one extension registration. Values live until disconnect or unload. */
interface SessionData {

    fun current(player: PlayerId): Connection?

    fun <T : Any> key(path: String, type: Class<T>): SessionKey<T>

    fun clear(connection: Connection)

}

interface SessionKey<T : Any> {

    val id: ContentId

    operator fun get(connection: Connection): T?

    /** A null value removes this key. Returns false if the connection or owner has retired. */
    fun put(connection: Connection, value: T?): Boolean

}
