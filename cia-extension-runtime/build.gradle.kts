plugins {
    `java-library`
    alias(libs.plugins.kotlin.jvm)
}

dependencies {
    api(project(":cia-sdk"))
    api(project(":cia-game-runtime"))
    api(libs.kotlinx.coroutines.core)
    compileOnlyApi(libs.slf4j.api)
    compileOnly(libs.jspecify)

    testCompileOnly(libs.jspecify)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.slf4j.api)
}

val samples = configurations.create("extensionSamples") {
    isCanBeConsumed = false
    isTransitive = false
}

dependencies {
    samples(project(":cia-example-extension-java"))
    samples(project(":cia-example-extension-kotlin"))
    testImplementation(project(path = ":cia-sdk", configuration = "kotlinSupportElements"))
    testImplementation(libs.junit.jupiter)
    testRuntimeOnly(libs.junit.platform.launcher)
}

tasks.test {
    inputs.files(samples)
    systemProperty("cia.samples", samples.asPath)
    systemProperty("cia.version", project.version.toString())
}
