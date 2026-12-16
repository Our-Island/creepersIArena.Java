package top.ourisland.creepersiarena.core.config

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.junit.jupiter.api.io.TempDir
import org.slf4j.helpers.NOPLogger.NOP_LOGGER
import java.nio.file.Path
import java.util.*
import kotlin.io.path.createDirectory
import kotlin.io.path.writeText

class TranslationsTest {

    @Test
    fun reloadAndRollbackStayLocalToTheHost(@TempDir directory: Path) {
        val lang = directory.resolve("lang").createDirectory()
        val file = lang.resolve("en_us.properties")
        file.writeText("cia.prefix=[A]\nhello=Hello {0}")
        val first = Translations(directory, NOP_LOGGER, "missing")
        val restore = first.checkpoint()
        file.writeText("cia.prefix=[B]\nhello=你好 {0}")
        val second = Translations(directory, NOP_LOGGER, "en_us")

        assertEquals("[A]Hello Sam", first.message("hello", "Sam"))
        first.reload("en_us")
        assertEquals("[B]你好 Sam", first.message("hello", "Sam"))
        restore()
        assertEquals("[A]Hello Sam", first.message("hello", "Sam"))
        assertEquals("你好 {0}", second["hello"])
        assertNull(first["unknown"])
        assertThrows<MissingResourceException> { first.message("unknown") }
    }

}
