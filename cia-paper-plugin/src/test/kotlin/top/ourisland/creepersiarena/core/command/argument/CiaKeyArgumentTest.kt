package top.ourisland.creepersiarena.core.command.argument

import com.mojang.brigadier.StringReader
import com.mojang.brigadier.exceptions.CommandSyntaxException
import io.papermc.paper.command.brigadier.argument.CustomArgumentType
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test
import top.ourisland.creepersiarena.game.api.ContentId

class CiaKeyArgumentTest {

    @Test
    fun isRegisteredAsPaperCustomArgument() {
        assertInstanceOf(
            CustomArgumentType::class.java,
            CiaKeyArgument.ciaKey()
        )
    }

    @Test
    fun parsesStrictNamespacedIdIncludingNestedPath() {
        val reader = StringReader("cia:creeper/crossbow")
        val parsed = CiaKeyArgument.ciaKey().parse(reader)
        assertEquals(ContentId.parse("cia:creeper/crossbow"), parsed)
        assertEquals(reader.string.length, reader.cursor)
    }

    @Test
    fun rejectsBareId() {
        assertThrows(
            CommandSyntaxException::class.java,
            { CiaKeyArgument.ciaKey().parse(StringReader("battle")) },
        )
    }

    @Test
    fun rejectsPathOutsideCiaSyntax() {
        assertThrows(
            CommandSyntaxException::class.java,
            { CiaKeyArgument.ciaKey().parse(StringReader("cia:bad.path")) },
        )
    }

}
