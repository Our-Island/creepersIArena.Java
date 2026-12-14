package top.ourisland.creepersiarena.core.extension.metadata

import top.ourisland.creepersiarena.extension.api.Descriptor
import top.ourisland.creepersiarena.extension.api.ExtensionId
import top.ourisland.creepersiarena.extension.api.LoadOrder
import top.ourisland.creepersiarena.game.api.Namespace
import java.io.IOException
import java.io.InputStream
import java.nio.file.Files
import java.nio.file.Path
import java.util.jar.JarFile

class CiaExtensionDescriptorReader {

    fun read(jarPath: Path): Descriptor {
        if (!Files.isRegularFile(jarPath))
            throw CiaExtensionDescriptorException("Extension jar does not exist: $jarPath")

        return readFrom(jarPath.toString()) {
            JarFile(jarPath.toFile()).use { jar ->
                val name = Descriptor.DESCRIPTOR_ENTRY
                val entry = jar.getJarEntry(name)?.takeUnless { it.isDirectory }
                    ?: throw CiaExtensionDescriptorException("Missing $name in $jarPath")
                read(jar.getInputStream(entry), "$jarPath!$name")
            }
        }
    }

    fun read(input: InputStream, sourceName: String?): Descriptor {
        val source = sourceName.takeUnless { it.isNullOrBlank() }
            ?: Descriptor.DESCRIPTOR_ENTRY
        return readFrom(source) {
            val parser = DescriptorParser(source)
            input.bufferedReader().useLines { it.forEachIndexed(parser::accept) }
            parser.descriptor()
        }
    }

    private inline fun readFrom(source: String, read: () -> Descriptor): Descriptor =
        try {
            read()
        } catch (cause: IOException) {
            throw CiaExtensionDescriptorException(
                "Failed to read extension descriptor from $source", cause
            )
        }

}

private val className = Regex("""[A-Za-z_$][A-Za-z\d_$]*(\.[A-Za-z_$][A-Za-z\d_$]*)+""")
private val entryPattern = Regex("^([^:]+):(.*)$")

private class DescriptorParser(private val source: String) {

    private val scalars = mutableMapOf<String, String>()
    private val authors = mutableListOf<String>()
    private val required = mutableListOf<String>()
    private val optional = mutableListOf<String>()
    private var section = ""
    private var items: MutableList<String>? = null
    private var line = 0

    fun accept(index: Int, raw: String) {
        line = index + 1
        val content = raw.stripComment()
        if (content.isBlank()) return
        val indent = content.takeWhile { it == ' ' }.length
        val text = content.trim()
        if (text.startsWith("- ")) {
            val item = text.drop(2).trim().unquote()
            if (item.isBlank()) invalid("List item must not be blank")
            items?.add(item) ?: invalid("List item is not inside a supported list")
            return
        }

        val match = entryPattern.matchEntire(text) ?: invalid("Expected key: value")
        val key = match.groupValues[1].trim()
        val value = match.groupValues[2].trim()
        if (key.isBlank()) invalid("Key must not be blank")
        when {
            indent == 0 ->
                root(key, value)

            section == "authors" ->
                invalid("authors must use list items or an inline list")

            section !in listOf("dependencies", "load") ->
                invalid("Unexpected nested key under $section")

            indent < 2 ->
                invalid("$section children must be indented")

            section == "load" -> {
                if (key != "order") invalid("Unsupported load key: $key")
                scalars["load.order"] = scalar(key, value)
            }

            else -> {
                val target = when (key) {
                    "required" -> required
                    "optional" -> optional
                    else -> invalid("Unsupported dependency key: $key")
                }
                items = target
                target += inlineList(key, value)
            }
        }
    }

    private fun root(key: String, value: String) {
        section = key
        items = null
        when (key) {
            "id", "namespace", "name", "version", "main", "api-version", "cia-version" ->
                scalars[key] = scalar(key, value)

            "authors" -> {
                items = authors
                authors += inlineList(key, value)
            }

            "dependencies", "load" ->
                if (value.isNotBlank())
                    invalid("$key must be a mapping")

            else -> invalid("Unknown root key: $key")
        }
    }

    private fun scalar(key: String, value: String) =
        value.unquote().ifBlank { invalid("$key must have a value") }

    private fun inlineList(key: String, value: String): List<String> {
        if (value.isBlank())
            return emptyList()
        if (!value.startsWith('[') || !value.endsWith(']'))
            invalid("$key must be a list")
        return value
                .drop(1)
                .dropLast(1)
                .trim()
                .split(',')
                .dropLastWhile(String::isEmpty)
                .map {
                    it.trim().unquote().ifBlank { invalid("$key contains a blank item") }
                }
    }

    private fun invalid(message: String): Nothing =
        throw CiaExtensionDescriptorException("$source:$line: $message")

    private fun requireScalar(key: String) =
        scalars[key]
            ?: throw CiaExtensionDescriptorException("$source: missing required key $key")

    private inline fun <T> parse(message: String, block: () -> T): T =
        try {
            block()
        } catch (cause: IllegalArgumentException) {
            throw CiaExtensionDescriptorException("$source: $message", cause)
        }

    private fun extensionId(value: String, field: String) =
        parse("invalid $field '$value'") { ExtensionId(value) }

    fun descriptor(): Descriptor {
        val id = requireScalar("id")
        val namespace = requireScalar("namespace")
        val name = requireScalar("name")
        val version = requireScalar("version")
        val main = requireScalar("main")
        val api = requireScalar("api-version")
        val apiVersion = parse("api-version must be a positive integer") {
            api.toInt().also {
                if (it < 1)
                    throw NumberFormatException("api-version must be positive")
            }
        }
        val ciaVersion = requireScalar("cia-version")
        val order = parse("load.order must be one of EARLY, NORMAL, LATE") {
            scalars["load.order"]?.let { LoadOrder.valueOf(it.trim().uppercase()) }
                ?: LoadOrder.NORMAL
        }
        val parsedId = extensionId(id, "id")
        if (!className.matches(main))
            throw CiaExtensionDescriptorException("$source: main must be a fully-qualified Java class name")

        val dependencies = required.map { extensionId(it, "required dependency") }
        val integrations = optional.map { extensionId(it, "optional dependency") }
        val parsedNamespace = parse("invalid namespace: $namespace") { Namespace(namespace) }
        if (namespace == "core" || namespace == "minecraft")
            throw CiaExtensionDescriptorException("$source: reserved namespace: $namespace")

        return Descriptor(
            parsedId,
            parsedNamespace,
            name,
            version,
            main,
            apiVersion,
            ciaVersion,
            order,
            authors,
            dependencies,
            integrations
        )
    }

}

private fun String.unquote(): String =
    when {
        length >= 2 && first() in "'\"" && first() == last() -> substring(1, lastIndex)
        else -> this
    }

private fun String.stripComment(): String {
    var quote: Char? = null
    forEachIndexed { index, char ->
        if (char in "'\"" && getOrNull(index - 1) != '\\') {
            when (quote) {
                null -> quote = char
                char -> quote = null
            }
        }
        if (char == '#' && quote == null)
            return take(index).trimEnd()
    }
    return trimEnd()
}

class CiaExtensionDescriptorException @JvmOverloads constructor(
    message: String,
    cause: Throwable? = null
) : RuntimeException(message, cause)
