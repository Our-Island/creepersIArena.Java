plugins {
    `java-library`
    alias(libs.plugins.kotlin.jvm)
}

dependencies {
    api(project(":cia-sdk"))
    compileOnlyApi(libs.slf4j.api)
    api(libs.kotlinx.coroutines.core)
    testImplementation(project(path = ":cia-sdk", configuration = "kotlinSupportElements"))
    testImplementation(libs.slf4j.api)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.junit.jupiter)
    testRuntimeOnly(libs.junit.platform.launcher)
}
