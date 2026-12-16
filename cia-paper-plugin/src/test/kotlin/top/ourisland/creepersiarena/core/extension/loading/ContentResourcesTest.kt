package top.ourisland.creepersiarena.core.extension.loading

import org.bukkit.configuration.file.YamlConfiguration
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test
import top.ourisland.creepersiarena.extension.api.Descriptor
import top.ourisland.creepersiarena.extension.api.ExtensionId
import top.ourisland.creepersiarena.extension.api.LoadOrder
import top.ourisland.creepersiarena.extension.runtime.CiaExtensionClassLoader
import top.ourisland.creepersiarena.game.api.Namespace
import java.io.InputStreamReader
import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.nio.file.Path
import java.util.Properties

class ContentResourcesTest {

    @org.junit.jupiter.api.io.TempDir
    lateinit var tempDir: Path

    @Test
    fun installsResourceOnlyWhenTargetIsMissing() {
        val resources = tempDir.resolve("resources")
        Files.createDirectories(resources.resolve("defaults"))
        Files.writeString(
            resources.resolve("defaults/skill.yml"),
            "generated: true\n",
            StandardCharsets.UTF_8,
        )
        val context = context(resources)
        context.installResource("defaults/skill.yml", "skill.yml")
        context.installResource("defaults/skill.yml", "skill.yml")
        assertEquals(
            "generated: true\n",
            Files.readString(
                tempDir.resolve("plugin-data/skill.yml"),
                StandardCharsets.UTF_8,
            ),
        )
        assertEquals(
            listOf("skill.yml"),
            context.snapshot().installedResources,
        )
    }

    private fun context(resourcesRoot: Path): ContentResources {
        val descriptor = Descriptor(
            ExtensionId("resource-extension"),
            Namespace("resource"),
            "Resource Extension",
            "1.0.0",
            "com.example.ResourceExtension",
            2,
            "0.1.0",
            LoadOrder.NORMAL,
            listOf(),
            listOf(),
            listOf(),
        )
        val classLoader = CiaExtensionClassLoader(
            arrayOf(resourcesRoot.toUri().toURL()),
            javaClass.classLoader,
        )
        return ContentResources(
            null,
            descriptor,
            classLoader,
            tempDir.resolve("plugin-data"),
        )
    }

    @Test
    fun mergeYamlResourceAddsMissingKeysWithoutOverwritingUserValues() {
        val resources = tempDir.resolve("yaml-resources")
        Files.createDirectories(resources.resolve("defaults"))
        Files.writeString(
            resources.resolve("defaults/config.yml"),
            "game:\n  modes:\n    resource:\n      battle:\n        max-team: 4\n        respawn-time: 10\n      steal:\n        prepare-time: 30\n",
            StandardCharsets.UTF_8,
        )
        val target = tempDir.resolve("plugin-data/config.yml")
        Files.createDirectories(target.parent)
        Files.writeString(
            target,
            "game:\n  modes:\n    resource:\n      battle:\n        max-team: 2\n",
            StandardCharsets.UTF_8,
        )
        val context = context(resources)
        context.mergeYamlResource("defaults/config.yml", "config.yml")
        val merged = YamlConfiguration.loadConfiguration(target.toFile())
        assertEquals(2, merged.getInt("game.modes.resource.battle.max-team"))
        assertEquals(
            10,
            merged.getInt("game.modes.resource.battle.respawn-time"),
        )
        assertEquals(
            30,
            merged.getInt("game.modes.resource.steal.prepare-time"),
        )
        assertEquals(
            listOf("config.yml"),
            context.snapshot().mergedYamlResources,
        )
    }

    @Test
    fun mergePropertiesResourceAddsMissingKeysWithoutOverwritingUserTranslations() {
        val resources = tempDir.resolve("properties-resources")
        Files.createDirectories(resources.resolve("lang"))
        Files.writeString(
            resources.resolve("lang/en_us.properties"),
            "cia.core.reload=Reloaded\ncia.job.creeper.name=Creeper\n",
            StandardCharsets.UTF_8,
        )
        val target = tempDir.resolve("plugin-data/lang/en_us.properties")
        Files.createDirectories(target.parent)
        Files.writeString(
            target,
            "cia.core.reload=Custom Reloaded\n",
            StandardCharsets.UTF_8,
        )
        val context = context(resources)
        context.mergePropertiesResource("lang/en_us.properties", "lang/en_us.properties")
        val merged = Properties()
        InputStreamReader(Files.newInputStream(target), StandardCharsets.UTF_8).use { reader ->
            merged.load(reader)
        }
        assertEquals(
            "Custom Reloaded",
            merged.getProperty("cia.core.reload"),
        )
        assertEquals(
            "Creeper",
            merged.getProperty("cia.job.creeper.name", "").trim(),
        )
        assertEquals(
            listOf("lang/en_us.properties"),
            context.snapshot().mergedPropertiesResources,
        )
    }

    @Test
    fun resourceTargetsCannotEscapePluginDataFolder() {
        val resources = tempDir.resolve("escape-resources")
        Files.createDirectories(resources)
        Files.writeString(
            resources.resolve("file.txt"),
            "content",
            StandardCharsets.UTF_8,
        )
        val context = context(resources)
        assertThrows(
            IllegalArgumentException::class.java,
            { context.installResource("file.txt", "../outside.txt") },
        )
    }

}
