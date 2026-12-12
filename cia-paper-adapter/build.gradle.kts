plugins {
    `java-library`
}

dependencies {
    implementation(project(":cia-paper-api"))
    compileOnly(libs.paper.api)
    compileOnly(libs.jspecify)
}
