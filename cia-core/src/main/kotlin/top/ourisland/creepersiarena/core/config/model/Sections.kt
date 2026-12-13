package top.ourisland.creepersiarena.core.config.model

import org.bukkit.configuration.ConfigurationSection
import org.bukkit.configuration.MemoryConfiguration

internal fun ConfigurationSection.detached(): ConfigurationSection {
    val root = MemoryConfiguration()
    val path = currentPath.orEmpty()
    val target =
        if (path.isEmpty())
            root
        else
            root.createSection(path)
    copyInto(target)
    return target
}

private fun ConfigurationSection.copyInto(target: ConfigurationSection): Unit =
    getValues(false)
            .forEach { (key, value) ->
                when (value) {
                    is ConfigurationSection -> value.copyInto(target.createSection(key))
                    else -> target[key] = copyValue(value)
                }
            }

private fun copyValue(value: Any?): Any? =
    when (value) {
        is List<*> -> value.map(::copyValue)
        is Map<*, *> -> value.mapValues { copyValue(it.value) }
        is ByteArray -> value.copyOf()
        else -> value
    }
