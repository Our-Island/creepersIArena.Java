package top.ourisland.creepersiarena.api.testsupport

import org.bukkit.World
import org.bukkit.entity.Player
import java.lang.reflect.Proxy
import java.util.*

object TestBukkit {

    @JvmStatic
    fun player(id: UUID): Player =
        proxy(
            "getUniqueId",
            id,
            "player-$id"
        )

    @JvmStatic
    @JvmOverloads
    fun world(name: String = "world"): World =
        proxy(
            "getUID",
            UUID.nameUUIDFromBytes(name.toByteArray()),
            name
        )

    private inline fun <reified T> proxy(
        idMethod: String,
        id: UUID,
        name: String
    ): T =
        Proxy.newProxyInstance(
            javaClass.classLoader,
            arrayOf(T::class.java)
        ) { _, method, _ ->
            when (method.name) {
                idMethod -> id
                "getName" -> name
                else -> defaultValue(method.returnType)
            }
        } as T

    private fun defaultValue(type: Class<*>): Any? =
        when (type) {
            Boolean::class.java -> false
            Byte::class.java -> 0.toByte()
            Short::class.java -> 0.toShort()
            Int::class.java -> 0
            Long::class.java -> 0L
            Float::class.java -> 0f
            Double::class.java -> 0.0
            Char::class.java -> '\u0000'
            else -> null
        }

}
