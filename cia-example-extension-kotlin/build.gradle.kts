plugins {
    `java-library`
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.ksp)
}

dependencies {
    compileOnly(project(":cia-sdk"))
    compileOnly(project(path = ":cia-sdk", configuration = "kotlinSupportElements"))
    ksp(project(":cia-sdk"))
    ksp(project(path = ":cia-sdk", configuration = "metadataProcessor"))
}

ksp {
    arg("cia.extension.version", project.version.toString())
}

tasks.jar {
    archiveExtension.set("cia.jar")
}
