plugins {
    `java-library`
}

base {
    archivesName.set("cia-example-extension-java")
}

val legacy = sourceSets.create("legacy")

dependencies {
    compileOnly(project(":cia-extension-api"))
    add(legacy.compileOnlyConfigurationName, project(":cia-paper-api"))
    add(legacy.compileOnlyConfigurationName, libs.paper.api)
    add(legacy.compileOnlyConfigurationName, libs.jspecify)
    add(
        legacy.annotationProcessorConfigurationName,
        project(mapOf("path" to ":cia-paper-api", "configuration" to "metadataProcessor"))
    )
}

tasks.jar {
    from(legacy.output)
    archiveExtension.set("cia.jar")
}

tasks.named<JavaCompile>(legacy.compileJavaTaskName) {
    options.compilerArgs.add("-Acia.extension.version=${project.version}")
}
