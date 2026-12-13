plugins {
    `java-library`
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.ksp)
}

dependencies {
    compileOnly(project(":cia-kotlin-api"))
    ksp(project(mapOf("path" to ":cia-paper-api", "configuration" to "metadataProcessor")))
}

ksp {
    arg("cia.extension.version", project.version.toString())
}

tasks.jar {
    archiveExtension.set("cia.jar")
}
