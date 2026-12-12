plugins {
    `java-library`
    alias(libs.plugins.kotlin.jvm)
}

dependencies {
    api(project(":cia-extension-api"))
    api(libs.kotlinx.coroutines.core)
}
