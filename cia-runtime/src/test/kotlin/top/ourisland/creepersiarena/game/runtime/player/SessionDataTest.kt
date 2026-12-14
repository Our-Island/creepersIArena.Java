package top.ourisland.creepersiarena.game.runtime.player

import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import top.ourisland.creepersiarena.game.api.Namespace
import top.ourisland.creepersiarena.game.api.PlayerId
import top.ourisland.creepersiarena.game.api.player.SessionKey
import java.util.*

class SessionDataTest {

    private val connections = PlayerLifecycleManager()
    private val player = PlayerId(UUID.randomUUID())
    private val connection = connections.connect(player)
    private val scope = connections.scope(Namespace("sample"))
    private val key = scope.key("round/score", Int::class.javaObjectType)

    @Test
    fun identicalNamesCannotBypassOwnerIsolation() {
        val other = connections.scope(Namespace("sample"))
        val otherKey = other.key("round/score", Int::class.javaObjectType)
        val same = scope.key("round/score", Int::class.javaObjectType)
        val second = connections.connect(PlayerId(UUID.randomUUID()))
        assertEquals("sample:round/score", key.id.asString())
        assertTrue(key.put(connection, 11))
        assertTrue(key.put(second, 22))
        assertTrue(otherKey.put(connection, 33))
        assertEquals(11, same[connection])
        scope.clear(connection)
        assertNull(key[connection])
        assertEquals(22, key[second])
        assertEquals(33, otherKey[connection])
        scope.close()
        assertFalse(key.put(second, 42))
        assertNull(key[second])
        assertEquals(33, otherKey[connection])
    }

    @Test
    fun reloadRetainsDataAndStaleConnectionsCannotTouchTheReplacement() {
        key.put(connection, 1)
        assertEquals(1, key[connections.restore(player)])
        val next = connections.connect(player)
        assertNull(key[connection])
        assertNull(key[next])
        assertTrue(key.put(next, 2))
        assertFalse(key.put(connection, 3))
        scope.clear(connection)
        assertFalse(connections.disconnect(connection, Departure.QUIT))
        assertEquals(2, key[next])
        assertTrue(connections.disconnect(next, Departure.KICK))
        assertFalse(key.put(next, 4))
        assertNull(key[next])
        assertNull(scope.current(player))
    }

    @Test
    @Suppress("UNCHECKED_CAST")
    fun wrongTypesFailBeforeOverwritingAndNullRemovesTheValue() {
        key.put(connection, 7)
        val erased = key as SessionKey<Any>
        assertThrows<IllegalArgumentException> { erased.put(connection, "wrong") }
        assertEquals(7, key[connection])
        assertTrue(key.put(connection, null))
        assertNull(key[connection])
    }

}
