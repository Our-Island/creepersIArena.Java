plugins {
    `java-library`
    `java-test-fixtures`
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.kotlin.plugin.lombok)
}

base {
    archivesName.set("cia-paper-api")
}

val processor = sourceSets.create("processor")
val processorJar = tasks.register<Jar>("processorJar") {
    archiveClassifier.set("processor")
    from(processor.output)
}
val metadataProcessor = configurations.consumable("metadataProcessor") {
    extendsFrom(configurations.getByName(processor.implementationConfigurationName))
    outgoing.artifact(processorJar)
}

dependencies {
    api(project(":cia-game-api"))
    api(project(":cia-extension-api"))
    compileOnlyApi(libs.slf4j.api)
    compileOnly(libs.paper.api)
    compileOnly(libs.jspecify)
    compileOnly(libs.lombok)
    annotationProcessor(libs.lombok)

    add(processor.implementationConfigurationName, project(":cia-extension-api"))
    add(processor.compileOnlyConfigurationName, libs.ksp.api)
    testFixturesImplementation(libs.paper.api)
    testImplementation(processor.output)

    testImplementation(libs.paper.api)
    testImplementation(libs.junit.jupiter)
    testRuntimeOnly(libs.junit.platform.launcher)
}

val javaVersionInt = libs.versions.java.get().toInt()

kotlin {
    jvmToolchain(javaVersionInt)
}

kotlinLombok {
    lombokConfigurationFile(rootProject.file("lombok.config"))
}
