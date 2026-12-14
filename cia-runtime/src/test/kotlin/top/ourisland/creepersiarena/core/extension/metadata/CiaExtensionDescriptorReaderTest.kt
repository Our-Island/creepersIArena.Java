package top.ourisland.creepersiarena.core.extension.metadata

import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.junit.jupiter.api.io.TempDir
import top.ourisland.creepersiarena.extension.api.Descriptor
import top.ourisland.creepersiarena.extension.api.LoadOrder
import java.nio.file.Files
import java.nio.file.Path
import java.util.jar.JarEntry
import java.util.jar.JarOutputStream

class CiaExtensionDescriptorReaderTest {

    private val reader = CiaExtensionDescriptorReader()

    @TempDir
    lateinit var tempDir: Path

    @Test
    fun readsDescriptorFromJar() {
        val jar = createJar(
            /*language=YAML*/ """
                id: custom-warrior
                namespace: custom
                name: Custom Warrior
                version: 1.0.0
                main: com.example.CustomWarriorExtension
                api-version: 1
                cia-version: "[0.1.0,0.2.0)"
                authors:
                  - Our Island
                  - Contributor
                dependencies:
                  required:
                    - cia-default-content
                  optional: [ some-other-extension ]
                load:
                  order: EARLY
            """.trimIndent()
        )

        val descriptor = reader.read(jar)

        assertEquals("custom-warrior", descriptor.id.value)
        assertEquals("custom", descriptor.namespace.value)
        assertEquals("Custom Warrior", descriptor.name)
        assertEquals("1.0.0", descriptor.version)
        assertEquals("com.example.CustomWarriorExtension", descriptor.mainClass)
        assertEquals(1, descriptor.apiVersion)
        assertEquals("[0.1.0,0.2.0)", descriptor.ciaVersion)
        assertEquals(LoadOrder.EARLY, descriptor.order)
        assertEquals(2, descriptor.authors.size)
        assertEquals("Our Island", descriptor.authors.first())
        assertEquals("cia-default-content", descriptor.required.first().value)
        assertEquals("some-other-extension", descriptor.optional.first().value)
    }

    private fun createJar(descriptor: String): Path {
        val jar = Files.createTempFile(tempDir, "extension-", ".cia.jar")
        JarOutputStream(Files.newOutputStream(jar)).use { output ->
            output.putNextEntry(JarEntry(Descriptor.DESCRIPTOR_ENTRY))
            output.write(descriptor.toByteArray())
            output.closeEntry()
        }
        return jar
    }

    @Test
    fun defaultsLoadOrderAndAllowsEmptyLists() {
        val jar = createJar(
            /*language=YAML*/ """
                id: minimal-extension
                namespace: custom
                name: Minimal Extension
                version: 1.0.0
                main: com.example.MinimalExtension
                api-version: 1
                cia-version: 0.1.0
                authors: [ ]
                dependencies:
                  required: [ ]
                  optional: [ ]
            """.trimIndent()
        )

        val descriptor = reader.read(jar)

        assertEquals(LoadOrder.NORMAL, descriptor.order)
        assertTrue(descriptor.authors.isEmpty())
        assertTrue(descriptor.required.isEmpty())
        assertTrue(descriptor.optional.isEmpty())
    }

    @Test
    fun rejectsMissingDescriptorEntry() {
        val jar = tempDir.resolve("missing.cia.jar")
        JarOutputStream(Files.newOutputStream(jar)).use { output ->
            output.putNextEntry(JarEntry("placeholder.txt"))
            output.write("placeholder".toByteArray())
            output.closeEntry()
        }

        val ex = assertThrows<CiaExtensionDescriptorException> { reader.read(jar) }

        assertTrue(ex.message.orEmpty().contains(Descriptor.DESCRIPTOR_ENTRY))
    }

    @Test
    fun rejectsInvalidExtensionId() {
        val jar = createJar(
            /*language=YAML*/ """
                id: Invalid Extension
                namespace: custom
                name: Invalid Extension
                version: 1.0.0
                main: com.example.InvalidExtension
                api-version: 1
                cia-version: 0.1.0
                authors: [ ]
                dependencies:
                  required: [ ]
                  optional: [ ]
            """.trimIndent()
        )

        val ex = assertThrows<CiaExtensionDescriptorException> { reader.read(jar) }

        assertTrue(ex.message.orEmpty().contains("invalid id"))
    }

    @Test
    fun rejectsMissingRequiredMainClass() {
        val jar = createJar(
            /*language=YAML*/ """
                id: no-main
                namespace: custom
                name: No Main
                version: 1.0.0
                api-version: 1
                cia-version: 0.1.0
                authors: [ ]
                dependencies:
                  required: [ ]
                  optional: [ ]
            """.trimIndent()
        )

        val ex = assertThrows<CiaExtensionDescriptorException> { reader.read(jar) }

        assertTrue(ex.message.orEmpty().contains("main"))
        assertFalse(ex.message.orEmpty().isBlank())
    }

}
