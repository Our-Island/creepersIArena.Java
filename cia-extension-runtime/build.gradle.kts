plugins {
    `java-library`
    alias(libs.plugins.kotlin.jvm)
}

dependencies {
    implementation(project(":cia-extension-api"))
    compileOnly(libs.lombok)
    annotationProcessor(libs.lombok)
}

val samples = configurations.create("extensionSamples") {
    isCanBeConsumed = false
    isTransitive = false
}

dependencies {
    samples(project(":cia-example-extension-java"))
    samples(project(":cia-example-extension-kotlin"))
    testImplementation(project(":cia-content-dsl"))
    testImplementation(libs.junit.jupiter)
    testRuntimeOnly(libs.junit.platform.launcher)
}

tasks.test {
    inputs.files(samples)
    systemProperty("cia.samples", samples.asPath)
}
