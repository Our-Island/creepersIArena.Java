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
    "sdk" to emptySet(),
    "runtime" to setOf("sdk"),
    "paper-api" to setOf("sdk"),
    "paper-adapter" to setOf("sdk", "runtime", "paper-api"),
    "default-content" to setOf("sdk", "paper-api"),
    "paper-plugin" to setOf("sdk", "paper-api", "runtime", "paper-adapter"),
    "example-extension-java" to setOf("sdk"),
    "example-extension-kotlin" to setOf("sdk"),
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
                "sdk", "runtime",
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
                        if (module == "sdk" || module == "example-extension-java") {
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
                    "sdk", "runtime",
                    "example-extension-java", "example-extension-kotlin" -> platform

                    "paper-plugin", "paper-api" -> schedulers
                    "default-content" ->
                        schedulers + "top/ourisland/creepersiarena/core/"

                    else -> emptyList()
                }
                if (denied.isNotEmpty()) {
                    output.get().asFileTree.matching { include("**/*.class") }.forEach { file ->
                        val bytes = file.readText(Charsets.ISO_8859_1)
                        val reducer =
                            file.nameWithoutExtension.substringBefore('$').endsWith("Reducer")
                        val rules = module == "default-content" &&
                                "/defaultcontent/game/mode/" in file.invariantSeparatorsPath &&
                                "/rules/" in file.invariantSeparatorsPath
                        val game = module == "runtime" &&
                                "/game/runtime/" in file.invariantSeparatorsPath
                        val core = "top/ourisland/creepersiarena/core/"
                        val feature = module == "paper-plugin" &&
                                file.invariantSeparatorsPath.substringAfter("/$core", "")
                                        .substringBefore('/') in setOf(
                            "ability", "config", "database", "economy", "extension", "game",
                            "job", "player", "utils"
                        )
                        val restricted = when {
                            feature -> denied + listOf("${core}bootstrap/", "${core}command/")

                            game -> denied + listOf(
                                "top/ourisland/creepersiarena/extension/runtime/",
                                "top/ourisland/creepersiarena/core/"
                            )

                            rules -> buildList {
                                addAll(denied)
                                addAll(platform)
                                addAll(
                                    listOf(
                                        "top/ourisland/creepersiarena/paper/",
                                        "top/ourisland/creepersiarena/defaultcontent/game/mode/battle/paper/",
                                        "top/ourisland/creepersiarena/defaultcontent/game/mode/steal/paper/"
                                    )
                                )
                            }

                            reducer -> denied + platform
                            else -> denied
                        }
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
