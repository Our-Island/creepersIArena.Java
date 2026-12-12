plugins {
    `java-library`
    alias(libs.plugins.kotlin.jvm)
}

dependencies {
    compileOnly(project(":cia-content-dsl"))
}

tasks.jar {
    archiveExtension.set("cia.jar")
}
