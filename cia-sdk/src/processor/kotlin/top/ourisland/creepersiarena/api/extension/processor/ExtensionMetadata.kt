package top.ourisland.creepersiarena.api.extension.processor

import top.ourisland.creepersiarena.api.extension.annotation.CiaExtensionInfo
import top.ourisland.creepersiarena.api.identity.CiaKeySyntax
import top.ourisland.creepersiarena.extension.api.Descriptor

internal object ExtensionMetadata {

    const val PROVIDER = "top.ourisland.creepersiarena.extension.api.ICiaExtension"
    private const val DESCRIPTOR = Descriptor.DESCRIPTOR_ENTRY
    const val VERSION = "cia.extension.version"

    private val ID_PATTERN = Regex("[a-z0-9][a-z0-9._-]*")
    private val RESERVED_NAMESPACES = setOf("core", "minecraft")

    fun errors(info: CiaExtensionInfo): List<String> =
        buildList {
            validateIdentity(info, Descriptor.CURRENT_API_VERSION)
            validateDependencies(
                info.id,
                info.requiredDependencies,
                info.optionalDependencies
            )
            validateControlCharacters(info)
        }

    fun write(
        info: CiaExtensionInfo,
        main: String,
        version: String?,
        writeResource: (String, String) -> Unit
    ) {
        writeResource(DESCRIPTOR, descriptor(info, main, version))
        writeResource("META-INF/services/$PROVIDER", "$main\n")
    }

    private fun descriptor(
        info: CiaExtensionInfo,
        main: String,
        option: String?
    ): String =
        buildString {
            val version = info.version.trim()
                    .ifEmpty { option?.trim().orEmpty() }
                    .ifEmpty { "unspecified" }
            val ciaVersion = info.ciaVersion.trim().ifEmpty { version }

            appendLine("id: ${quote(info.id)}")
            appendLine("namespace: ${quote(info.namespace)}")
            appendLine("name: ${quote(info.name)}")
            appendLine("version: ${quote(version)}")
            appendLine("main: ${quote(main)}")
            appendLine("api-version: ${info.apiVersion}")
            appendLine("cia-version: ${quote(ciaVersion)}")
            field("authors", info.authors)
            appendLine("dependencies:")
            field("required", info.requiredDependencies, indent = "  ")
            field("optional", info.optionalDependencies, indent = "  ")
            appendLine("load:")
            appendLine("  order: ${info.loadOrder.name}")
        }

    private fun MutableList<String>.validateIdentity(
        info: CiaExtensionInfo,
        expectedVersion: Int
    ) {
        if (!ID_PATTERN.matches(info.id)) {
            add("CIA extension id must match [a-z0-9_.-]+: ${info.id}")
        }
        try {
            CiaKeySyntax.requireNamespace(info.namespace)
        } catch (error: IllegalArgumentException) {
            add(error.message ?: "Invalid namespace")
        }
        if (info.namespace in RESERVED_NAMESPACES) {
            add("CIA extension namespace is reserved: ${info.namespace}")
        }
        if (info.name.isBlank()) {
            add("CIA extension name must not be blank")
        }
        if (info.apiVersion != expectedVersion) {
            add("CIA extension apiVersion must be $expectedVersion, got ${info.apiVersion}")
        }
    }

    private fun MutableList<String>.validateDependencies(
        selfId: String,
        vararg groups: Array<out String>
    ) {
        val seen = mutableSetOf<String>()
        groups.forEach { group ->
            group.forEach { id ->
                if (!ID_PATTERN.matches(id))
                    add("Invalid dependency id: $id")
                if (id == selfId)
                    add("Extension cannot depend on itself: $id")
                if (!seen.add(id))
                    add("Duplicate dependency: $id")
            }
        }
    }

    private fun MutableList<String>.validateControlCharacters(info: CiaExtensionInfo) {
        rejectControlChar(info.name)
        rejectControlChar(info.version)
        rejectControlChar(info.ciaVersion)
        info.authors.forEach { rejectControlChar(it) }
    }

    private fun MutableList<String>.rejectControlChar(value: String) {
        if (value.any(Char::isISOControl)) {
            add("Control character in extension metadata")
        }
    }

    private fun quote(value: String): String =
        buildString(value.length + 2) {
            append('"')
            value.forEach {
                when (it) {
                    '\\' -> append("\\\\")
                    '"' -> append("\\\"")
                    '\n' -> append("\\n")
                    '\r' -> append("\\r")
                    '\t' -> append("\\t")
                    else -> append(it)
                }
            }
            append('"')
        }

    private fun StringBuilder.field(
        key: String,
        values: Array<out String>,
        indent: String = ""
    ) {
        append("$indent$key:")
        if (values.isEmpty()) {
            appendLine(" [ ]")
            return
        }
        appendLine()
        values.forEach { appendLine("$indent  - ${quote(it)}") }
    }

}
