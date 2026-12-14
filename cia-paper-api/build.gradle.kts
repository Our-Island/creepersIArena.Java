plugins {
    `java-library`
    `java-test-fixtures`
    alias(libs.plugins.kotlin.jvm)
}

base {
    archivesName.set("cia-paper-api")
}

dependencies {
    api(project(":cia-sdk"))
    compileOnlyApi(libs.slf4j.api)
    compileOnly(libs.paper.api)
    compileOnly(libs.jspecify)

    testFixturesImplementation(libs.paper.api)

    testImplementation(libs.paper.api)
    testImplementation(libs.junit.jupiter)
    testRuntimeOnly(libs.junit.platform.launcher)
}

val javaVersionInt = libs.versions.java.get().toInt()

kotlin {
    jvmToolchain(javaVersionInt)
}
