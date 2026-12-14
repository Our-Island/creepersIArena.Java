plugins {
    `java-library`
}

base {
    archivesName.set("cia-example-extension-java")
}

dependencies {
    compileOnly(project(":cia-extension-api"))
    annotationProcessor(
        project(
            mapOf(
                "path" to ":cia-paper-api",
                "configuration" to "metadataProcessor"
            )
        )
    )
}

tasks.jar {
    archiveExtension.set("cia.jar")
}

tasks.withType<JavaCompile>().configureEach {
    options.compilerArgs.add("-Acia.extension.version=${project.version}")
}
