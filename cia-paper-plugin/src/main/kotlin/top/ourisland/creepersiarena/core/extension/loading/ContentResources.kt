package top.ourisland.creepersiarena.core.extension.loading

import org.bukkit.configuration.ConfigurationSection
import org.bukkit.configuration.file.YamlConfiguration
import org.bukkit.plugin.Plugin
import top.ourisland.creepersiarena.extension.api.Descriptor
import top.ourisland.creepersiarena.extension.runtime.CiaExtensionClassLoader
import java.io.InputStream
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.nio.file.Path
import java.util.*

class ContentResources(
    private val plugin: Plugin?,
    private val descriptor: Descriptor,
    private val classLoader: ClassLoader,
    private val pluginDataFolder: Path,
) {

    private val installedResources = mutableListOf<String>()

    private val mergedYamlResources = mutableListOf<String>()

    private val mergedPropertiesResources = mutableListOf<String>()

    private fun loadTargetYaml(target: Path, targetPath: String): YamlConfiguration {
        if (Files.exists(target)) {
            return YamlConfiguration.loadConfiguration(target.toFile())
        }
        val yml = YamlConfiguration()
        if (plugin == null) {
            return yml
        }
        plugin.getResource(targetPath).use { input ->
            if (input != null) {
                InputStreamReader(input, StandardCharsets.UTF_8).use { reader ->
                    yml.load(reader)
                }
            }
        }
        return yml
    }

    private fun mergeYamlSection(
        source: ConfigurationSection,
        destination: YamlConfiguration,
        prefix: String,
    ): Boolean {
        var changed = false
        source.getKeys(false).forEach {
            val path = if (prefix.isEmpty()) it else "$prefix.$it"
            val sourceSection = source.getConfigurationSection(it)
            if (sourceSection != null) {
                if (!destination.isConfigurationSection(path)) {
                    if (!destination.contains(path)) {
                        destination.createSection(path)
                        changed = true
                    } else {
                        return@forEach
                    }
                }
                changed = mergeYamlSection(sourceSection, destination, path) || changed
            } else if (!destination.contains(path)) {
                destination.set(path, source.get(it))
                changed = true
            }
        }
        return changed
    }

    fun installResource(resourcePath: String, targetPath: String) {
        remember(installedResources, targetPath)
        val target = resolvePluginDataTarget(targetPath)
        if (Files.exists(target)) {
            return
        }

        try {
            Files.createDirectories(target.parent)
            openResource(resourcePath).use {
                Files.copy(it, target)
            }
            logInfo(
                "[Extension] {} installed resource {} -> {}",
                descriptor.id,
                resourcePath,
                targetPath,
            )
        } catch (ex: Exception) {
            throw CiaExtensionLoadException(
                "Failed to install resource $resourcePath for extension ${descriptor.id}",
                ex,
            )
        }
    }

    fun mergeYamlResource(resourcePath: String, targetPath: String) {
        remember(mergedYamlResources, targetPath)
        val target = resolvePluginDataTarget(targetPath)
        try {
            Files.createDirectories(target.parent)
            val source = YamlConfiguration()
            openResource(resourcePath)
                    .bufferedReader(StandardCharsets.UTF_8)
                    .use { source.load(it) }
            val destination = loadTargetYaml(target, targetPath)
            val changed = mergeYamlSection(source, destination, "")
            if (changed || !Files.exists(target)) {
                destination.save(target.toFile())
                logInfo(
                    "[Extension] {} merged YAML resource {} -> {}",
                    descriptor.id,
                    resourcePath,
                    targetPath,
                )
            }
        } catch (ex: Exception) {
            throw CiaExtensionLoadException(
                "Failed to merge YAML resource $resourcePath for extension ${descriptor.id}",
                ex,
            )
        }
    }

    fun mergePropertiesResource(resourcePath: String, targetPath: String) {
        remember(mergedPropertiesResources, targetPath)
        val target = resolvePluginDataTarget(targetPath)
        try {
            Files.createDirectories(target.parent)
            val source = Properties()
            openResource(resourcePath)
                    .bufferedReader(StandardCharsets.UTF_8)
                    .use { source.load(it) }
            val destination = loadTargetProperties(target, targetPath)
            var changed = false
            source.stringPropertyNames().forEach {
                if (!destination.containsKey(it)) {
                    destination.setProperty(it, source.getProperty(it))
                    changed = true
                }
            }
            if (changed || !Files.exists(target)) {
                OutputStreamWriter(
                    Files.newOutputStream(target),
                    StandardCharsets.UTF_8
                ).use {
                    destination.store(
                        it,
                        "Generated by CreepersIArena extension ${descriptor.id}",
                    )
                }
                logInfo(
                    "[Extension] {} merged properties resource {} -> {}",
                    descriptor.id,
                    resourcePath,
                    targetPath,
                )
            }
        } catch (ex: Exception) {
            throw CiaExtensionLoadException(
                "Failed to merge properties resource $resourcePath for extension ${descriptor.id}",
                ex,
            )
        }
    }

    private fun loadTargetProperties(target: Path, targetPath: String): Properties {
        val props = Properties()
        if (Files.exists(target)) {
            Files.newBufferedReader(target, StandardCharsets.UTF_8).use { reader ->
                props.load(reader)
            }
            return props
        }
        if (plugin == null) {
            return props
        }
        plugin.getResource(targetPath).use { input ->
            if (input != null) {
                InputStreamReader(input, StandardCharsets.UTF_8).use { reader ->
                    props.load(reader)
                }
            }
        }
        return props
    }

    fun snapshot(): ExtensionRegistrationSnapshot =
        ExtensionRegistrationSnapshot(
            listOf(),
            listOf(),
            listOf(),
            listOf(),
            installedResources.toList(),
            mergedYamlResources.toList(),
            mergedPropertiesResources.toList(),
        )

    private fun remember(values: MutableList<String>, value: String) {
        if (!values.contains(value)) {
            values.add(value)
        }
    }

    internal fun resolvePluginDataTarget(targetPath: String): Path {
        val cleaned = when {
            targetPath.startsWith("/") -> targetPath.substring(1)
            else -> targetPath
        }
        val target = pluginDataFolder.resolve(cleaned).normalize()
        if (!target.startsWith(pluginDataFolder.normalize())) {
            throw IllegalArgumentException(
                "Extension resource target escapes plugin data folder: $targetPath",
            )
        }
        return target
    }

    private fun openResource(resourcePath: String): InputStream {
        val cleaned = when {
            resourcePath.startsWith("/") -> resourcePath.substring(1)
            else -> resourcePath
        }
        val input: InputStream?
        try {
            input = when (classLoader) {
                is CiaExtensionClassLoader -> classLoader.openLocalResource(cleaned)
                else -> classLoader.getResourceAsStream(cleaned)
            }
        } catch (ex: Exception) {
            throw CiaExtensionLoadException(
                "Failed to open resource $cleaned from extension ${descriptor.id}",
                ex,
            )
        }
        if (input == null) {
            throw CiaExtensionLoadException(
                "Extension ${descriptor.id} does not contain resource $cleaned",
            )
        }
        return input
    }

    private fun logInfo(message: String, vararg args: Any) {
        val log = plugin?.slF4JLogger
        log?.info(message, *args)
    }

}
