plugins {
    `java-library`
}

base {
    archivesName.set("cia-example-extension-java")
}

val legacy = sourceSets.create("legacy")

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
    add(
        legacy.compileOnlyConfigurationName,
        project(":cia-paper-api")
    )
    add(
        legacy.compileOnlyConfigurationName,
        libs.paper.api
    )
    add(
        legacy.compileOnlyConfigurationName,
        libs.jspecify
    )
    add(
        legacy.annotationProcessorConfigurationName,
        project(mapOf("path" to ":cia-paper-api", "configuration" to "metadataProcessor"))
    )
}

tasks.jar {
    archiveExtension.set("cia.jar")
}

val legacyJar = tasks.register<Jar>("legacyJar") {
    from(legacy.output)
    archiveClassifier.set("legacy")
    archiveExtension.set("cia.jar")
}

tasks.assemble { dependsOn(legacyJar) }

tasks.withType<JavaCompile>().configureEach {
    options.compilerArgs.add("-Acia.extension.version=${project.version}")
}
