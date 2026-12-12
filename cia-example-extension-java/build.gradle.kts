plugins {
    `java-library`
}

base {
    archivesName.set("cia-example-extension-java")
}

dependencies {
    compileOnly(project(":cia-extension-api"))
    annotationProcessor(project(":cia-extension-api"))
    compileOnly(libs.paper.api)
    compileOnly(libs.jspecify)
}

tasks.jar {
    archiveExtension.set("cia.jar")
}

tasks.compileJava {
    options.compilerArgs.add("-Acia.extension.version=${project.version}")
}
