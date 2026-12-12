plugins {
    `java-library`
    alias(libs.plugins.kotlin.jvm)
}

dependencies {
    api(project(":cia-paper-api"))
    implementation(project(":cia-game-runtime"))
    implementation(libs.kotlinx.coroutines.core)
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

val defaultContent = project(":cia-default-content")
    .extensions.getByType<SourceSetContainer>().named("main").map { it.output.classesDirs }

dependencies {
    add(probe.compileOnlyConfigurationName, files(defaultContent))
    add(probe.implementationConfigurationName, sourceSets.main.get().output)
}

tasks.register<Jar>("probeJar") {
    archiveClassifier.set("probe")
    duplicatesStrategy = DuplicatesStrategy.EXCLUDE
    from(probe.output)
    from(defaultContent) {
        include("**/defaultcontent/game/mode/steal/runtime/mining/**")
    }
    from(probe.runtimeClasspath.elements.map { files ->
        files.map { if (it.asFile.extension == "jar") zipTree(it) else it.asFile }
    })
    exclude("META-INF/*.SF", "META-INF/*.RSA", "META-INF/*.DSA", "**/module-info.class")
}
