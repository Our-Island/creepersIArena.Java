package top.ourisland.creepersiarena.extension.runtime

import org.intellij.lang.annotations.Language
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.junit.jupiter.api.io.TempDir
import org.slf4j.helpers.NOPLogger.NOP_LOGGER
import top.ourisland.creepersiarena.core.extension.loading.CiaExtensionLoadException
import top.ourisland.creepersiarena.core.extension.loading.ExtensionDiscovery
import top.ourisland.creepersiarena.core.identity.NamespaceRegistry
import top.ourisland.creepersiarena.extension.api.ExtensionId
import top.ourisland.creepersiarena.extension.api.ICiaExtension
import java.io.File
import java.nio.file.Path
import java.util.jar.JarEntry
import java.util.jar.JarOutputStream
import kotlin.io.path.copyTo
import kotlin.io.path.deleteExisting
import kotlin.io.path.outputStream
import kotlinx.coroutines.test.runTest

class ExtensionDiscoveryTest {

    @TempDir
    lateinit var directory: Path
    private val version = System.getProperty("cia.version")
    private val discovery = ExtensionDiscovery(2, version)

    private fun candidate(
        id: String,
        order: String = "NORMAL",
        required: String = "",
        optional: String = "",
        namespace: String = id,
        api: Int = 2,
        requirement: String = version
    ): Path {
        val path = directory.resolve("$id.cia.jar")
        JarOutputStream(path.outputStream()).use {
            it.putNextEntry(JarEntry("cia-extension.yml"))
            it.write(
                /* language=YAML*/ """
                id: $id
                namespace: $namespace
                name: Sample
                main: example.Invalid
                version: 1.0.0
                api-version: $api
                cia-version: "$requirement"
                authors: [ ]
                dependencies:
                  required: [ $required ]
                  optional: [ $optional ]
                load:
                  order: $order
                """.trimIndent().toByteArray()
            )
            it.closeEntry()
            it.putNextEntry(JarEntry("META-INF/services/${ICiaExtension::class.java.name}"))
            it.write("example.First\nexample.Second\n".toByteArray())
            it.closeEntry()
        }
        return path
    }

    @Test
    fun dependenciesPrecedeOrderThenIdAndAbsentOptionalProvidersAreSkipped() {
        candidate("late", "LATE")
        candidate("beta")
        candidate("alpha", optional = "absent")
        candidate(
            "early",
            "EARLY",
            required = "late",
            optional = "optional"
        )
        candidate("optional", "LATE")
        assertEquals(
            listOf(
                "late",
                "optional",
                "early",
                "alpha",
                "beta"
            ),
            discovery.scan(directory).map { it.descriptor.id.value }
        )
    }

    @Test
    fun reportsCycleMissingDependenciesAndVersionFailuresBeforeLoadingClasses() {
        candidate("a", required = "b")
        candidate("b", optional = "a")
        candidate("c", required = "absent")
        candidate("old", api = 1)
        candidate("future", requirement = "999.0.0")
        val failure = assertThrows<CiaExtensionLoadException> {
            discovery.scan(directory)
        }
        val errors = listOf(
            "a -> b -> a",
            "missing extension absent",
            "descriptor API 1",
            "999.0.0"
        )
        errors.forEach {
            assertTrue(it in failure.message.orEmpty(), failure.message)
        }
    }

    @Test
    fun duplicateNamespaceAndBadProviderReleaseEarlierOwnersAndAllowRetry() = runTest {
        val namespaces = NamespaceRegistry()
        val host = ExtensionRuntime(
            this,
            version,
            NOP_LOGGER,
            { emptyList() },
            directory.resolve("extension-data"),
            namespaces = namespaces
        )
        val example = System.getProperty("cia.samples").substringBefore(File.pathSeparator)
        Path.of(example).copyTo(directory.resolve("example.cia.jar"))
        val duplicate = candidate("bad", namespace = "example")
        assertThrows<IllegalStateException> { host.load(directory) }
        assertEquals(1, namespaces.claims().size)
        assertEquals(0, host.revision)
        duplicate.deleteExisting()

        val invalid = candidate("bad", required = "example")
        assertThrows<IllegalArgumentException> { host.load(directory) }
        assertNull(host.definition(ExtensionId("example")))
        assertEquals(0, host.revision)
        assertEquals(1, namespaces.claims().size)
        invalid.deleteExisting()

        host.load(directory)
        host.close()
        assertEquals(1, namespaces.claims().size)
    }

}
