package top.ourisland.creepersiarena.extension.runtime

import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.junit.jupiter.api.io.TempDir
import org.slf4j.helpers.NOPLogger.NOP_LOGGER
import top.ourisland.creepersiarena.extension.api.ExtensionContext
import top.ourisland.creepersiarena.extension.api.ExtensionDefinition
import top.ourisland.creepersiarena.extension.api.ExtensionId
import top.ourisland.creepersiarena.extension.api.ICiaExtension
import top.ourisland.creepersiarena.game.api.ArenaId
import top.ourisland.creepersiarena.game.api.GameModeId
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

    @Test
    fun failedHostPreparationReleasesItsBindingsBeforeClosingTheProvider() =
        runTest {
            val sample = System.getProperty("cia.samples").substringBefore(File.pathSeparator)
            Path.of(sample).copyTo(directory.resolve("example.cia.jar"))
            val owner = ExtensionId("example")
            val released = mutableListOf<URLClassLoader>()
            val host = object : ExtensionHost {
                override fun bind(
                    source: ExtensionSource,
                    context: ExtensionContext,
                ): (Class<*>) -> Any? {
                    val loader = source.loader as URLClassLoader
                    context.own {
                        assertNotNull(loader.findResource("cia-extension.yml"))
                        released += loader
                    }
                    return { null }
                }

                override fun prepare(definitions: Map<ExtensionId, ExtensionDefinition>) {
                    assertEquals(1, definitions.getValue(owner).modes.size)
                    if (released.isEmpty()) error("host preparation failed")
                }
            }
            val runtime = ExtensionRuntime(
                this,
                System.getProperty("cia.version"),
                NOP_LOGGER,
                { emptyList() },
                directory.resolve("extension-data"),
                host = host,
            )
            val failure = assertThrows<IllegalStateException> { runtime.load(directory) }
            assertEquals("host preparation failed", failure.message)
            assertNull(runtime.definition(owner))
            assertEquals(0, runtime.revision)
            assertNull(released.single().findResource("cia-extension.yml"))

            runtime.load(directory)
            assertNotNull(runtime.definition(owner))
            runtime.close()
            assertEquals(2, released.size)
            assertNotSame(released.first(), released.last())
            assertNull(released.last().findResource("cia-extension.yml"))
        }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun generatedProvidersRunInRealSessionsAndReleaseTheirLoader() =
        runTest {
            val disabled = mutableSetOf<GameModeId>()
            val host = ExtensionRuntime(
                this,
                System.getProperty("cia.version"),
                NOP_LOGGER,
                { listOf(ArenaId("test")) },
                directory.resolve("extension-data"),
                disabledModes = { disabled },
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
                        assertFalse(mode.id() in host.playerModes)
                        disabled += mode.id()
                        assertThrows<IllegalArgumentException> { host.sessions.start(mode.id()) }
                        assertSame(session, host.sessions.active())
                        disabled.clear()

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
