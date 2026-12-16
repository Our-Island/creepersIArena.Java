import org.gradle.jvm.tasks.Jar
import java.util.zip.ZipFile

plugins {
    java
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.run.paper)
}

base {
    archivesName.set(rootProject.name)
}

dependencies {
    implementation(project(":cia-sdk"))
    implementation(project(":cia-paper-api"))
    implementation(project(":cia-paper-adapter"))
    implementation(project(":cia-runtime"))

    compileOnly(libs.paper.api)
    compileOnly(libs.jspecify)
    compileOnly(libs.luckperms.api)

    testImplementation(testFixtures(project(":cia-paper-api")))
    testImplementation(libs.paper.api)

    testImplementation(libs.junit.jupiter)
    testImplementation(libs.kotlinx.coroutines.test)
    testRuntimeOnly(libs.h2)
    testRuntimeOnly(libs.sqlite)
    testRuntimeOnly(libs.junit.platform.launcher)
}

val bundledModulePaths = listOf(
    ":cia-sdk",
    ":cia-runtime",
    ":cia-paper-api",
    ":cia-paper-adapter",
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
    val sdk = project(":cia-sdk").extensions.getByType<SourceSetContainer>()
    from(sdk.named("kotlinSupport").map { it.output })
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
    val version = project.version.toString()
    inputs.property("ciaVersion", version)
    inputs.files(plugin, content)
    doLast {
        val root = "top/ourisland/creepersiarena/"
        val contentPackage = "${root}defaultcontent/"
        val bundled = "META-INF/cia/bundled-extensions/cia-default-content.cia.jar"

        fun ZipFile.readText(path: String): String {
            val entry = requireNotNull(getEntry(path)) { "Missing $path in $name" }
            return getInputStream(entry).bufferedReader().use { it.readText().trim() }
        }

        fun ZipFile.requireClass(path: String) {
            check(getEntry("$path.class") != null) { "Missing $path.class in $name" }
        }

        ZipFile(content.get().asFile).use { jar ->
            val api = "top.ourisland.creepersiarena.extension.api.ICiaExtension"
            val entry = "top.ourisland.creepersiarena.defaultcontent.DefaultContentExtension"
            jar.requireClass(entry.replace('.', '/'))
            check(jar.readText("META-INF/services/$api") == entry)
            for (file in jar.entries().asSequence()) {
                if (file.name.endsWith(".class")) {
                    check(file.name.startsWith(contentPackage)) {
                        "Default Content bundles a foreign class: ${file.name}"
                    }
                }
            }
            val descriptor = jar.readText("cia-extension.yml").lines()
            check("api-version: 2" in descriptor)
            check("main: \"$entry\"" in descriptor)
            check("id: \"cia-default-content\"" in descriptor)
            check("namespace: \"cia\"" in descriptor)
            check("name: \"CreepersIArena Default Content\"" in descriptor)
            check("cia-version: \"$version\"" in descriptor)
            check("  order: EARLY" in descriptor)
        }

        ZipFile(plugin.get().asFile).use { jar ->
            val descriptor = jar.readText("paper-plugin.yml").lines()
            check(descriptor.none { it.trimStart().startsWith("folia-supported:") }) {
                "Production Folia support requires the full integration matrix"
            }
            for (key in listOf("main", "bootstrapper", "loader")) {
                val line = descriptor.single { it.startsWith("$key:") }
                jar.requireClass(line.substringAfter(':').trim().replace('.', '/'))
            }
            jar.requireClass("${root}game/api/GameSession")
            jar.requireClass("${root}extension/api/ICiaExtension")
            jar.requireClass("${root}content/dsl/ContentBuilder")
            jar.requireClass("${root}kotlin/api/ExtensionTasksKt")
            jar.requireClass("${root}game/runtime/GameSessionRuntime")
            jar.requireClass("${root}game/runtime/player/GameCoordinator")
            jar.requireClass("${root}extension/runtime/ExtensionRuntime")

            val retired = setOf(
                "core/game/GameManager",
                "core/game/flow/GameFlow",
                "api/annotation/CiaModeDef",
                "api/game/GameSession",
                "api/game/mode/GameRuntime",
                "api/game/mode/IGameMode",
                "api/game/mode/IModeTimeline",
                "api/game/mode/ModeLogic",
                "api/game/player/PlayerSession",
                "api/game/player/PlayerSessionStore",
            )
            val processors = setOf(
                "META-INF/services/javax.annotation.processing.Processor",
                "META-INF/services/com.google.devtools.ksp.processing.SymbolProcessorProvider",
            )
            for (file in jar.entries().asSequence()) {
                val path = file.name
                if (path.endsWith(".class")) {
                    val type = path.removePrefix(root).removeSuffix(".class").substringBefore('$')
                    check(type !in retired) { "Retired runtime type in plugin: $path" }
                }
                check(
                    !path.startsWith(contentPackage) &&
                            !path.startsWith("${root}api/extension/processor/") &&
                            path !in processors
                ) { "Unexpected entry in plugin: $path" }
                if (path.endsWith(".jar")) {
                    check(path == bundled) { "Unexpected nested JAR: $path" }
                }
            }
            val embedded = requireNotNull(jar.getEntry(bundled))
            jar.getInputStream(embedded).use {
                check(it.readBytes().contentEquals(content.get().asFile.readBytes()))
            }
            check(jar.readText("META-INF/cia/libraries.txt") == runtimeLibraries)
        }
    }
}

tasks.check { dependsOn(verifyPluginJar) }

tasks.register<Zip>("foliaCandidate") {
    group = "verification"
    description = "Package the full plugin with isolated Folia integration test metadata."
    dependsOn(verifyPluginJar)
    destinationDirectory.set(layout.buildDirectory.dir("integration/folia"))
    archiveFileName.set("cia-folia-test.jar")
    val production = tasks.jar.flatMap { it.archiveFile }
    from(production.map { zipTree(it) })
    filesMatching("paper-plugin.yml") {
        filter { line: String ->
            if (line.startsWith("api-version:")) "$line\nfolia-supported: true" else line
        }
    }
    doLast {
        ZipFile(production.get().asFile).use { source ->
            ZipFile(archiveFile.get().asFile).use { candidate ->
                fun ZipFile.files() = entries().asSequence()
                        .filterNot { it.isDirectory }
                        .map { it.name }
                        .toSet()

                check(source.files() == candidate.files())
                for (path in source.files()) {
                    val original = source.getInputStream(source.getEntry(path))
                            .use { it.readBytes() }
                    val copy = candidate.getInputStream(candidate.getEntry(path))
                            .use { it.readBytes() }
                    if (path == "paper-plugin.yml") {
                        val lines = copy.decodeToString().lines()
                        val flag = "folia-supported: true"
                        check(lines.count { it == flag } == 1)
                        check(lines - flag == original.decodeToString().lines())
                    } else {
                        check(original.contentEquals(copy)) { "Folia candidate differs at $path" }
                    }
                }
            }
        }
    }
}
