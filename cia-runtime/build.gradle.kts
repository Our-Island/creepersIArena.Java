plugins {
    `java-library`
    alias(libs.plugins.kotlin.jvm)
}

val samples = configurations.create("extensionSamples") {
    isCanBeConsumed = false
    isTransitive = false
}

dependencies {
    api(project(":cia-sdk"))
    api(libs.kotlinx.coroutines.core)
    compileOnlyApi(libs.slf4j.api)

    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.slf4j.api)
    testImplementation(project(path = ":cia-sdk", configuration = "kotlinSupportElements"))
    testImplementation(libs.junit.jupiter)
    testRuntimeOnly(libs.junit.platform.launcher)

    samples(project(":cia-example-extension-java"))
    samples(project(":cia-example-extension-kotlin"))
}

tasks.test {
    inputs.files(samples)
    systemProperty("cia.samples", samples.asPath)
    systemProperty("cia.version", project.version.toString())
}
