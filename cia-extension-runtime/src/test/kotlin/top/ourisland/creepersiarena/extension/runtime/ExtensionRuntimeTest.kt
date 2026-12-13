package top.ourisland.creepersiarena.extension.runtime

import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import org.slf4j.helpers.NOPLogger.NOP_LOGGER
import top.ourisland.creepersiarena.extension.api.ExtensionId
import top.ourisland.creepersiarena.extension.api.ICiaExtension
import top.ourisland.creepersiarena.game.api.ArenaId
import top.ourisland.creepersiarena.game.api.Outcome
import top.ourisland.creepersiarena.game.api.PlayerId
import java.io.File
import java.net.URLClassLoader
import java.nio.file.Path
import java.util.*
import java.util.jar.JarFile
import kotlin.io.path.copyTo
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest

class ExtensionRuntimeTest {

    @TempDir
    lateinit var directory: Path

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun generatedProvidersRunInRealSessionsAndReleaseTheirLoader() = runTest {
        val host = ExtensionRuntime(
            this,
            System.getProperty("cia.version"),
            NOP_LOGGER,
            { listOf(ArenaId("test")) },
            directory.resolve("extension-data")
        )
        val target = directory.resolve("example.cia.jar")
        val owner = ExtensionId("example")
        val descriptors = System.getProperty("cia.samples")
                .split(File.pathSeparator)
                .map { file ->
                    Path.of(file).copyTo(target, overwrite = true)
                    val revision = host.revision
                    val descriptor = host.load(directory).single()

                    assertEquals(owner, descriptor.id)
                    assertTrue(directory.resolve("extension-data/example").toFile().isDirectory)
                    assertEquals(2, descriptor.apiVersion)
                    assertEquals(revision + 1, host.revision)

                    val definition = requireNotNull(host.definition(owner))
                    val mode = definition.modes.single()
                    val loader = mode.javaClass.classLoader as URLClassLoader

                    assertNotNull(loader.findResource("cia-extension.yml"))

                    val session = host.sessions.start(mode.id())
                    val command =
                        definition.skills.single().executor.command(PlayerId(UUID.randomUUID()))

                    assertEquals(Outcome.ACCEPTED, session.send(command).outcome)
                    runCurrent()
                    assertEquals(2L, session.snapshot().revision())
                    assertEquals(0L, host.sessions.metrics()?.rejected)

                    host.unload(owner)
                    assertEquals(revision + 2, host.revision)
                    assertNull(host.definition(owner))
                    assertNull(host.sessions.active())
                    assertNull(loader.findResource("cia-extension.yml"))
                    assertEquals(Outcome.CLOSED, session.send(command).outcome)

                    JarFile(file).use { jar ->
                        fun text(name: String) = jar.getInputStream(jar.getJarEntry(name))
                                .bufferedReader().use { it.readText() }

                        assertEquals(
                            descriptor.mainClass + "\n",
                            text("META-INF/services/${ICiaExtension::class.java.name}")
                        )
                        text("cia-extension.yml").replace(descriptor.mainClass, "<provider>")
                    }
                }

        host.close()
        assertEquals(2, descriptors.size)
        val version = System.getProperty("cia.version")
        val expected =
            /* language=YAML*/ """
            id: "example"
            namespace: "example"
            name: "CIA Example"
            version: "$version"
            main: "<provider>"
            api-version: 2
            cia-version: "$version"
            authors:
              - "Our Island"
            dependencies:
              required: [ ]
              optional: [ ]
            load:
              order: NORMAL
            """.trimIndent()
        descriptors.forEach {
            assertEquals(expected, it.trimEnd())
        }
    }

}
