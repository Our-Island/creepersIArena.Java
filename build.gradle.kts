plugins {
    alias(libs.plugins.kotlin.jvm) apply false
    alias(libs.plugins.run.paper) apply false
}

val javaVersionInt = libs.versions.java.get().toInt()

allprojects {
    group = property("group") as String
    version = property("version") as String
    description = property("description") as String

    repositories {
        maven {
            name = "papermc-repo"
            url = uri("https://repo.papermc.io/repository/maven-public/")
        }
        mavenCentral()
    }
}

subprojects {
    plugins.withType<JavaPlugin> {
        extensions.configure<JavaPluginExtension> {
            val jv = JavaVersion.toVersion(javaVersionInt)
            sourceCompatibility = jv
            targetCompatibility = jv

            toolchain.languageVersion.set(JavaLanguageVersion.of(javaVersionInt))
        }

        tasks.withType<JavaCompile>().configureEach {
            options.encoding = "UTF-8"
            options.release.set(javaVersionInt)
        }

        tasks.withType<Test>().configureEach {
            useJUnitPlatform()
            failOnNoDiscoveredTests = false
        }
    }
}

val allowedProjects = mapOf(
    "game-api" to emptySet(),
    "game-runtime" to setOf("game-api"),
    "paper-api" to setOf("game-api", "extension-api"),
    "paper-adapter" to setOf("game-api", "game-runtime", "paper-api"),
    "extension-api" to setOf("game-api"),
    "extension-runtime" to setOf("extension-api", "game-api", "game-runtime"),
    "kotlin-api" to setOf("extension-api", "game-api"),
    "core" to setOf(
        "game-api",
        "paper-api",
        "extension-api",
        "game-runtime",
        "paper-adapter",
        "extension-runtime"
    ),
    "default-content" to setOf(
        "extension-api",
        "game-api",
        "paper-api",
        "kotlin-api"
    ),
    "paper-plugin" to setOf("core", "game-runtime", "paper-adapter", "extension-runtime"),
    "example-extension-java" to setOf("extension-api"),
    "example-extension-kotlin" to setOf("extension-api", "kotlin-api"),
)

subprojects {
    plugins.withType<JavaPlugin> {
        val module = name.removePrefix("cia-")
        val allowed = allowedProjects.getValue(module).map { ":cia-$it" }.toSet()
        val main = extensions.getByType<SourceSetContainer>().named("main")
        val output = main.map { it.output.classesDirs }
        val mainPaths = listOf(
            configurations.named("compileClasspath"),
            configurations.named("runtimeClasspath")
        )
        val verifyBoundaries = tasks.register("verifyBoundaries") {
            dependsOn(tasks.named("classes"))
            val projectPaths = providers.provider {
                mainPaths.flatMap {
                    it.get().allDependencies.withType<ProjectDependency>()
                            .map { dep -> dep.path }
                }.distinct()
            }
            val isolated = module in setOf(
                "game-api", "game-runtime", "extension-api", "extension-runtime", "kotlin-api",
                "example-extension-java", "example-extension-kotlin"
            )
            val classpath = providers.provider {
                mainPaths.flatMap { path ->
                    path.get().incoming.resolutionResult.allComponents.map { it.id.displayName }
                }.distinct()
            }
            if (isolated) inputs.property("resolvedClasspath", classpath)
            inputs.property("projectPaths", projectPaths)
            inputs.files(output)
            doLast {
                val forbidden = projectPaths.get().toSet() - allowed
                check(forbidden.isEmpty()) { "$module cannot depend on $forbidden" }
                if (isolated) {
                    val denied = buildList {
                        add("project :cia-paper-")
                        add("io.papermc.paper:")
                        if (module in setOf(
                                "game-api",
                                "extension-api",
                                "example-extension-java"
                            )
                        ) {
                            add("org.jetbrains.kotlinx:kotlinx-coroutines")
                        }
                    }
                    val leaks = classpath.get().filter { id -> denied.any(id::startsWith) }
                    check(leaks.isEmpty()) { "$module exposes $leaks" }
                }
                val schedulers = listOf(
                    "io/papermc/paper/threadedregions/scheduler/",
                    "org/bukkit/scheduler/"
                )
                val platform = listOf(
                    "org/bukkit/",
                    "io/papermc/",
                    "com/destroystokyo/paper/"
                )
                val denied = when (module) {
                    "game-api", "game-runtime", "extension-api", "extension-runtime", "kotlin-api",
                    "example-extension-java", "example-extension-kotlin" -> platform

                    "core", "paper-plugin", "paper-api" -> schedulers
                    "default-content" ->
                        schedulers + "top/ourisland/creepersiarena/core/"

                    else -> emptyList()
                }
                if (denied.isNotEmpty()) {
                    output.get().asFileTree.matching { include("**/*.class") }.forEach { file ->
                        val bytes = file.readText(Charsets.ISO_8859_1)
                        val reducer =
                            file.nameWithoutExtension.substringBefore('$').endsWith("Reducer")
                        val restricted = if (reducer) denied + platform else denied
                        for (prefix in restricted) {
                            check(prefix !in bytes) { "$file references $prefix" }
                        }
                    }
                }
            }
        }
        tasks.named("check") { dependsOn(verifyBoundaries) }
    }
}
