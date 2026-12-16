package top.ourisland.creepersiarena.core.command.message

import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test

class CommandMessageRenderTest {

    @Test
    fun commandUsageRendersAClickableSuggestionWithoutRequiredPlaceholders() {
        val row = CommandUsage(
            "/ciaa config get <config|arena|skill> <node>",
            "Read one config value.",
        ).toMiniRow()
        assertTrue(row.contains("suggest_command:'/ciaa config get '"))
        assertTrue(row.contains("Read one config value."))
        assertFalse(row.contains("suggest_command:'/ciaa config get <"))
    }

    @Test
    fun commandUsageEscapesAttributeDelimiters() {
        assertEquals(
            "store\\\\name\\'s",
            CommandMessenger.escapeForAttribute("store\\name's"),
        )
    }

    @Test
    fun commandPanelUsesFallbackTitleAndDefensivelyCopiesRows() {
        val sourceRows = ArrayList(listOf("first"))
        val panel = CommandPanel(" ", sourceRows)
        sourceRows.add("second")
        assertEquals("CreepersIArena", panel.title)
        assertEquals(listOf("first"), panel.rows)
        assertThrows(
            UnsupportedOperationException::class.java,
            { (panel.rows as MutableList).add("third") },
        )
    }

}
