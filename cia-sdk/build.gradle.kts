plugins {
    `java-library`
    alias(libs.plugins.kotlin.jvm)
}

val kotlinSupport = sourceSets.create("kotlinSupport")
val processor = sourceSets.create("processor")

fun SourceSet.export(configuration: String, classifier: String) {
    val archive = tasks.register<Jar>("${name}Jar") {
        archiveClassifier.set(classifier)
        from(output)
    }
    tasks.assemble { dependsOn(archive) }
    configurations.consumable(configuration) {
        extendsFrom(configurations.getByName(implementationConfigurationName))
        outgoing.artifact(archive)
    }
}

kotlinSupport.export("kotlinSupportElements", "kotlin-support")
processor.export("metadataProcessor", "processor")

dependencies {
    compileOnly(libs.jspecify)
    for (source in listOf(kotlinSupport, processor)) {
        add(source.compileOnlyConfigurationName, sourceSets.main.get().output)
        add(source.implementationConfigurationName, libs.kotlin.stdlib)
    }
    add(kotlinSupport.implementationConfigurationName, libs.kotlinx.coroutines.core)
    add(processor.compileOnlyConfigurationName, libs.ksp.api)

    testImplementation(processor.output)
    testImplementation(libs.junit.jupiter)
    testRuntimeOnly(libs.junit.platform.launcher)
}
