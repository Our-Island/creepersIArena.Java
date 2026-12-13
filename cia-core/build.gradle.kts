plugins {
    `java-library`
    alias(libs.plugins.kotlin.jvm)
}

base {
    archivesName.set("cia-core")
}

dependencies {
    implementation(project(":cia-paper-adapter"))
    api(project(":cia-extension-runtime"))
    implementation(project(":cia-game-runtime"))
    api(project(":cia-extension-api"))
    api(project(":cia-paper-api"))
    compileOnly(libs.paper.api)

    compileOnly(libs.jspecify)

    testImplementation(testFixtures(project(":cia-paper-api")))
    testImplementation(libs.paper.api)
    testImplementation(libs.junit.jupiter)
    testRuntimeOnly(libs.h2)
    testRuntimeOnly(libs.sqlite)
    testRuntimeOnly(libs.junit.platform.launcher)
}

val javaVersionInt = libs.versions.java.get().toInt()

kotlin {
    jvmToolchain(javaVersionInt)
}
