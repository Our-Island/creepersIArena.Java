import org.gradle.jvm.tasks.Jar
import java.util.zip.ZipFile

plugins {
    java
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.kotlin.plugin.lombok)
    alias(libs.plugins.run.paper)
}

base {
    archivesName.set(rootProject.name)
}

dependencies {
    implementation(project(":cia-core"))
    implementation(project(":cia-extension-runtime"))
    implementation(project(":cia-paper-adapter"))
    implementation(project(":cia-game-runtime"))

    compileOnly(libs.paper.api)
    compileOnly(libs.jspecify)
    compileOnly(libs.luckperms.api)
    compileOnly(libs.lombok)
    annotationProcessor(libs.lombok)

    testImplementation(testFixtures(project(":cia-paper-api")))
    testImplementation(libs.paper.api)
    testCompileOnly(libs.lombok)
    testAnnotationProcessor(libs.lombok)

    testImplementation(libs.junit.jupiter)
    testRuntimeOnly(libs.junit.platform.launcher)
}

kotlinLombok {
    lombokConfigurationFile(rootProject.file("lombok.config"))
}

val bundledModulePaths = listOf(
    ":cia-game-api",
    ":cia-game-runtime",
    ":cia-paper-api",
    ":cia-paper-adapter",
    ":cia-extension-api",
    ":cia-extension-runtime",
    ":cia-kotlin-api",
    ":cia-core"
)
val defaultContentExtensionJar = project(":cia-default-content").tasks.named<Jar>("jar")
val runtimeLibraries = listOf(
    libs.kotlin.stdlib,
    libs.kotlinx.coroutines.coreJvm,
    libs.hikari,
    libs.sqlite,
    libs.h2,
    libs.mysql,
    libs.postgresql
).joinToString("\n") { it.get().toString() }

tasks.jar {
    for (modulePath in bundledModulePaths) {
        val module = project(modulePath)
        from(module.extensions.getByType<SourceSetContainer>().named("main").map { it.output })
    }
    duplicatesStrategy = DuplicatesStrategy.FAIL
}

tasks.processResources {
    from(defaultContentExtensionJar.flatMap { it.archiveFile }) {
        into("META-INF/cia/bundled-extensions")
        rename { "cia-default-content.cia.jar" }
    }
    inputs.property("runtimeLibraries", runtimeLibraries)
    filesMatching("META-INF/cia/libraries.txt") {
        expand("libraries" to runtimeLibraries)
    }

    val props = mapOf(
        "version" to project.version,
        "minecraft" to libs.versions.minecraft.get()
    )

    inputs.properties(props)
    filteringCharset = "UTF-8"

    filesMatching("paper-plugin.yml") {
        expand(props)
    }
}

tasks {
    runServer {
        minecraftVersion(libs.versions.minecraft.get())
    }
}

val verifyPluginJar = tasks.register("verifyPluginJar") {
    val plugin = tasks.jar.flatMap { it.archiveFile }
    val content = defaultContentExtensionJar.flatMap { it.archiveFile }
    inputs.files(plugin, content)
    doLast {
        ZipFile(plugin.get().asFile)
                .use { jar ->
                    val path = "META-INF/cia/bundled-extensions/cia-default-content.cia.jar"
                    val embedded = requireNotNull(jar.getEntry(path))
                    jar.getInputStream(embedded).use {
                        check(it.readBytes().contentEquals(content.get().asFile.readBytes()))
                    }
                    check(
                        jar.entries()
                                .asSequence()
                                .none {
                                    it.name.startsWith("top/ourisland/creepersiarena/defaultcontent/")
                                            || it.name.startsWith("top/ourisland/creepersiarena/api/extension/processor/")
                                            || it.name == "META-INF/services/javax.annotation.processing.Processor"
                                            || it.name == "META-INF/services/com.google.devtools.ksp.processing.SymbolProcessorProvider"
                                }
                    )
                    val metadata = requireNotNull(jar.getEntry("META-INF/cia/libraries.txt"))
                    jar.getInputStream(metadata)
                            .bufferedReader()
                            .use { check(it.readText().trim() == runtimeLibraries) }
                }
    }
}

tasks.check { dependsOn(verifyPluginJar) }
