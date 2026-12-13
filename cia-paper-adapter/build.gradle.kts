plugins {
    `java-library`
    alias(libs.plugins.kotlin.jvm)
}

dependencies {
    api(project(":cia-paper-api"))
    api(project(":cia-game-runtime"))
    api(libs.kotlinx.coroutines.core)
    testImplementation(libs.junit.jupiter)
    testRuntimeOnly(libs.junit.platform.launcher)
    compileOnly(libs.paper.api)
    compileOnly(libs.jspecify)
}

val probe = sourceSets.create("probe")

tasks.check {
    dependsOn(probe.classesTaskName)
}

configurations[probe.implementationConfigurationName].extendsFrom(configurations.implementation.get())
configurations[probe.compileOnlyConfigurationName].extendsFrom(configurations.compileOnly.get())

val contentSources = project(":cia-default-content").extensions.getByType<SourceSetContainer>()
val defaultContent = contentSources.named("main").map { it.output.classesDirs }
val scenarios = contentSources.named("test").map { it.output.classesDirs }

dependencies {
    add(probe.compileOnlyConfigurationName, files(defaultContent, scenarios))
    add(probe.implementationConfigurationName, testFixtures(project(":cia-paper-api")))
    add(probe.implementationConfigurationName, sourceSets.main.get().output)
}

tasks.register<Jar>("probeJar") {
    archiveClassifier.set("probe")
    duplicatesStrategy = DuplicatesStrategy.EXCLUDE
    from(probe.output)
    from(defaultContent) {
        include("**/defaultcontent/game/mode/**", "**/defaultcontent/Default*.class")
    }
    from(scenarios) {
        include("**/ModeScenario*.class", "**/DefaultContentIdentityTestSupport.class")
    }
    from(probe.runtimeClasspath.elements.map { files ->
        files.map { if (it.asFile.extension == "jar") zipTree(it) else it.asFile }
    })
    exclude("META-INF/*.SF", "META-INF/*.RSA", "META-INF/*.DSA", "**/module-info.class")
}
