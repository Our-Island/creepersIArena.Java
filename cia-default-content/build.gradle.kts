plugins {
    `java-library`
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.kotlin.plugin.lombok)
}

base {
    archivesName.set("cia-default-content")
}

dependencies {
    compileOnly(project(":cia-paper-api"))

    annotationProcessor(project(mapOf("path" to ":cia-paper-api", "configuration" to "metadataProcessor")))

    compileOnly(libs.paper.api)

    compileOnly(libs.jspecify)
    compileOnly(libs.lombok)
    annotationProcessor(libs.lombok)
    testCompileOnly(libs.lombok)
    testAnnotationProcessor(libs.lombok)

    testImplementation(project(":cia-paper-api"))
    testImplementation(project(":cia-game-runtime"))
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(testFixtures(project(":cia-paper-api")))
    testImplementation(libs.paper.api)
    testImplementation(libs.junit.jupiter)
    testRuntimeOnly(libs.junit.platform.launcher)
}

tasks.jar {
    archiveExtension.set("cia.jar")
}

tasks.compileJava {
    options.compilerArgs.add("-Acia.extension.version=${project.version}")
}

val javaVersionInt = libs.versions.java.get().toInt()

kotlin {
    jvmToolchain(javaVersionInt)
}

kotlinLombok {
    lombokConfigurationFile(rootProject.file("lombok.config"))
}
