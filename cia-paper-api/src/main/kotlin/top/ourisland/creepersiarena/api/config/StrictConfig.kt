package top.ourisland.creepersiarena.api.config

import org.bukkit.configuration.ConfigurationSection

object StrictConfig {

    @JvmStatic
    fun integer(
        section: ConfigurationSection?,
        key: String,
        defaultValue: Int,
        fullPath: String
    ): Int {
        val number = longValue(section, key, defaultValue.toLong(), fullPath)
        if (number !in Int.MIN_VALUE..Int.MAX_VALUE)
            invalid(fullPath, "integer", number)
        return number.toInt()
    }

    @JvmStatic
    fun longValue(
        section: ConfigurationSection?,
        key: String,
        defaultValue: Long,
        fullPath: String
    ): Long =
        when (val value = section.value(key)) {
            null -> defaultValue
            is Byte, is Short, is Int, is Long -> (value as Number).toLong()
            else -> invalid(fullPath, "integer", value)
        }

    @JvmStatic
    fun decimal(
        section: ConfigurationSection?,
        key: String,
        defaultValue: Double,
        fullPath: String
    ): Double {
        val value = section.value(key) ?: return defaultValue
        return (value as? Number)?.toDouble()?.takeIf(Double::isFinite)
            ?: invalid(fullPath, "finite number", value)
    }

    @JvmStatic
    fun bool(
        section: ConfigurationSection?,
        key: String,
        defaultValue: Boolean,
        fullPath: String
    ): Boolean =
        section.read<Boolean>(
            key,
            fullPath,
            "boolean"
        ) ?: defaultValue

    @JvmStatic
    fun string(
        section: ConfigurationSection?,
        key: String,
        defaultValue: String?,
        fullPath: String
    ): String? =
        section.read<String>(
            key,
            fullPath,
            "string"
        ) ?: defaultValue

    @JvmStatic
    fun list(
        section: ConfigurationSection?,
        key: String,
        defaultValue: List<*>,
        fullPath: String
    ): List<*> =
        java.util.List.copyOf(
            section.read<List<*>>(
                key,
                fullPath,
                "list"
            ) ?: defaultValue
        )

    @JvmStatic
    fun stringList(
        section: ConfigurationSection?,
        key: String,
        defaultValue: List<String>,
        fullPath: String
    ): List<String> {
        val values = section.read<List<*>>(key, fullPath, "string list")
            ?: return java.util.List.copyOf(defaultValue)
        return java.util.List.copyOf(values.mapIndexed { index, value ->
            value as? String
                ?: invalid("$fullPath[$index]", "string", value)
        })
    }

    @JvmStatic
    fun section(
        parent: ConfigurationSection?,
        key: String,
        fullPath: String
    ): ConfigurationSection? =
        parent.read(key, fullPath, "configuration section")

    private inline fun <reified T> ConfigurationSection?.read(
        key: String,
        path: String,
        type: String
    ): T? {
        val value = value(key) ?: return null
        return value as? T ?: invalid(path, type, value)
    }

    private fun ConfigurationSection?.value(key: String): Any? =
        when {
            this != null && contains(key) -> get(key)
            else -> null
        }

    private fun invalid(path: String, expected: String, actual: Any?): Nothing {
        val description = actual?.let { "${it.javaClass.simpleName} ($it)" } ?: "null"
        throw IllegalArgumentException("Invalid value at $path: expected $expected, got $description")
    }

}
