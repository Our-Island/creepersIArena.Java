plugins {
    `java-library`
}

base {
    archivesName.set("cia-example-extension-java")
}

dependencies {
    compileOnly(project(":cia-sdk"))
    annotationProcessor(project(":cia-sdk"))
    annotationProcessor(project(path = ":cia-sdk", configuration = "metadataProcessor"))
}

tasks.jar {
    archiveExtension.set("cia.jar")
}

tasks.withType<JavaCompile>().configureEach {
    options.compilerArgs.add("-Acia.extension.version=${project.version}")
}
