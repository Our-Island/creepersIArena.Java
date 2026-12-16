package top.ourisland.creepersiarena.core.command.argument

import com.mojang.brigadier.LiteralMessage
import com.mojang.brigadier.StringReader
import com.mojang.brigadier.context.CommandContext
import com.mojang.brigadier.exceptions.DynamicCommandExceptionType
import io.papermc.paper.command.brigadier.argument.ArgumentTypes
import io.papermc.paper.command.brigadier.argument.CustomArgumentType
import org.bukkit.NamespacedKey
import top.ourisland.creepersiarena.game.api.ContentId

object CiaKeyArgument : CustomArgumentType<ContentId, NamespacedKey> {

    private val invalid = DynamicCommandExceptionType {
        LiteralMessage("Expected a strict namespaced CIA id (namespace:path), got: $it")
    }

    fun ciaKey() =
        this

    fun get(context: CommandContext<*>, name: String): ContentId =
        context.getArgument(name, ContentId::class.java)

    override fun parse(reader: StringReader): ContentId {
        val start = reader.cursor
        while (reader.canRead() && !reader.peek().isWhitespace()) reader.skip()
        val value = reader.string.substring(start, reader.cursor)
        return try {
            ContentId.parse(value)
        } catch (_: IllegalArgumentException) {
            reader.cursor = start
            throw invalid.createWithContext(reader, value)
        }
    }

    override fun getNativeType() =
        ArgumentTypes.namespacedKey()

}
