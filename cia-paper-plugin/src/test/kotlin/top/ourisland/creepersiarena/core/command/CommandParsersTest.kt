package top.ourisland.creepersiarena.core.command

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

class CommandParsersTest {

    @Test
    fun parsesPrimitiveValuesBeforeStrings() {
        assertNull(CommandParsers.parseValue(" null "))
        assertEquals(true, CommandParsers.parseValue("yes"))
        assertEquals(false, CommandParsers.parseValue("OFF"))
        assertEquals(42, CommandParsers.parseValue("42"))
        assertEquals(
            3.5,
            (CommandParsers.parseValue("3.5") as Double),
            0.0001,
        )
        assertEquals(
            "hello world",
            CommandParsers.parseValue("'hello world'"),
        )
        assertEquals("plain", CommandParsers.parseValue("plain"))
    }

}
