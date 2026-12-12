plugins {
    `java-library`
    alias(libs.plugins.kotlin.jvm)
}

dependencies {
    compileOnly(project(":cia-kotlin-api"))
}

tasks.jar {
    archiveExtension.set("cia.jar")
}
