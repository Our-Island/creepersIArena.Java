package top.ourisland.creepersiarena.game.api

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows

class GameModeIdTest {

    @Test
    fun preservesStrictNamespacedIdentity() {
        val id = GameModeId.parse("cia:battle")

        assertEquals(GameModeId.parse("cia:battle"), id)
        assertEquals("cia", id.namespace().value)
        assertEquals("battle", id.path())
        assertEquals("cia:battle", id.asString())
    }

    @Test
    fun rejectsBareAndNormalizedInputs() {
        listOf(
            "",
            "battle",
            " CIA:Battle "
        ).forEach { raw ->
            assertThrows<IllegalArgumentException> { GameModeId.parse(raw) }
        }
    }

}
