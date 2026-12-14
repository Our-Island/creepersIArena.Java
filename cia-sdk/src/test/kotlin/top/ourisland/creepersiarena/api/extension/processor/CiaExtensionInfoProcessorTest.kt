package top.ourisland.creepersiarena.api.extension.processor

import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import top.ourisland.creepersiarena.extension.api.ICiaExtension
import java.nio.file.Path
import java.util.*
import javax.tools.DiagnosticCollector
import javax.tools.JavaFileObject
import javax.tools.StandardLocation
import javax.tools.ToolProvider
import kotlin.io.path.readLines
import kotlin.io.path.readText
import kotlin.io.path.writeText

class CiaExtensionInfoProcessorTest {

    @TempDir
    lateinit var directory: Path

    @Test
    fun generatesDescriptorAndServiceProvider() {
        val result = compile(
            source(
                "SampleExtension",
                "sample-extension",
                "Sample Extension",
                """
                    apiVersion = 2,
                    ciaVersion = "[0.1.0,0.2.0)",
                    authors = {"Alice", "Bob"},
                    requiredDependencies = {"base-extension"},
                    optionalDependencies = {"soft-extension"},
                    loadOrder = LoadOrder.LATE
                """.trimIndent()
            )
        )

        assertTrue(result.success, result.diagnostics)
        assertEquals(
            """
                id: "sample-extension"
                namespace: "sample"
                name: "Sample Extension"
                version: "1.2.3"
                main: "com.example.SampleExtension"
                api-version: 2
                cia-version: "[0.1.0,0.2.0)"
                authors:
                  - "Alice"
                  - "Bob"
                dependencies:
                  required:
                    - "base-extension"
                  optional:
                    - "soft-extension"
                load:
                  order: LATE
            """.trimIndent() + "\n",
            directory.resolve("cia-extension.yml").readText()
        )
        val service = "top.ourisland.creepersiarena.extension.api.ICiaExtension"
        assertEquals(
            "com.example.SampleExtension\n",
            directory.resolve("META-INF/services/$service").readText()
        )
    }

    @Test
    fun fallsBackToVersionOptionWhenAnnotationVersionIsBlank() {
        val result = compile(source("Versioned"))
        assertTrue(result.success, result.diagnostics)
        val lines = directory.resolve("cia-extension.yml").readLines()
        assertTrue("version: \"1.2.3\"" in lines)
        assertTrue("cia-version: \"1.2.3\"" in lines)
    }

    @Test
    fun rejectsUnsupportedApiVersion() {
        val result = compile(source("Future", extra = "apiVersion = 3"))
        assertFalse(result.success)
        assertTrue("apiVersion must be 2" in result.diagnostics, result.diagnostics)
    }

    @Test
    fun rejectsInvalidExtensionId() {
        val result = compile(source("Invalid", "Invalid Extension"))
        assertFalse(result.success)
        assertTrue("id must match" in result.diagnostics, result.diagnostics)
    }

    @Test
    fun rejectsMultipleAnnotatedEntryPoints() {
        val result = compile(source("First"), source("Second"))
        assertFalse(result.success)
        assertTrue("Only one @CiaExtensionInfo" in result.diagnostics, result.diagnostics)
    }

    private fun source(
        name: String,
        id: String = name.lowercase(),
        display: String = name,
        extra: String = ""
    ): Path {
        val options = if (extra.isEmpty()) "" else ", $extra"
        val file = directory.resolve("$name.java")
        file.writeText(
            """
                package com.example;

                import top.ourisland.creepersiarena.api.extension.annotation.CiaExtensionInfo;
                import top.ourisland.creepersiarena.extension.api.*;
                import java.util.List;

                @CiaExtensionInfo(id = "$id", namespace = "sample", name = "$display"$options)
                public final class $name implements ICiaExtension {
                    public ExtensionDefinition onLoad(ExtensionContext context) {
                        return new ExtensionDefinition(List.of(), List.of());
                    }

                    public void onEnable(ExtensionContext context) {}
                    public void onDisable(ExtensionContext context) {}
                }
            """.trimIndent()
        )
        return file
    }

    private fun compile(vararg sources: Path): Compilation {
        val compiler = checkNotNull(ToolProvider.getSystemJavaCompiler())
        val diagnostics = DiagnosticCollector<JavaFileObject>()
        val options = listOf(
            "-A${CiaExtensionInfoProcessor.OPTION_EXTENSION_VERSION}=1.2.3"
        )
        compiler.getStandardFileManager(diagnostics, Locale.ROOT, Charsets.UTF_8).use { files ->
            val classpath = listOf(ICiaExtension::class.java, Unit::class.java).map {
                Path.of(it.protectionDomain.codeSource.location.toURI())
            }
            files.setLocationFromPaths(StandardLocation.CLASS_PATH, classpath)
            files.setLocationFromPaths(StandardLocation.CLASS_OUTPUT, listOf(directory))
            val units = files.getJavaFileObjectsFromPaths(sources.toList())
            val task = compiler.getTask(null, files, diagnostics, options, null, units)
            task.setProcessors(listOf(CiaExtensionInfoProcessor()))
            val success = task.call()
            val messages = diagnostics.diagnostics.joinToString("\n") { it.getMessage(Locale.ROOT) }
            return Compilation(success, messages)
        }
    }

    private data class Compilation(val success: Boolean, val diagnostics: String)

}
