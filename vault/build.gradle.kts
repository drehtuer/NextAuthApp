plugins {
    alias(libs.plugins.kotlin.jvm)
    jacoco
}

kotlin {
    jvmToolchain(21)
}

dependencies {
    api(project(":domain"))
    // The only module that knows kotpass, so it stays out of the API (design.md, D3).
    implementation(libs.kotpass)
    // Types of kotpass's API, which it declares only for the runtime.
    implementation(libs.okio)

    testImplementation(testFixtures(project(":domain")))
    testImplementation(platform(libs.junit5.bom))
    testImplementation(libs.junit5.jupiter)
    testImplementation(libs.kotlin.test)
    testImplementation(libs.kotlinx.coroutines.test)
    testRuntimeOnly(libs.junit5.launcher)
}

tasks.test {
    useJUnitPlatform {
        excludeTags("keepassxc")
    }
}

// Exchanges files with keepassxc-cli, which the devcontainer and the CI job "exchange" have installed.
val exchangeTest = tasks.register<Test>("exchangeTest") {
    group = "verification"
    description = "Checks with KeePassXC that both can read each other's files."
    testClassesDirs = sourceSets.test.get().output.classesDirs
    classpath = sourceSets.test.get().runtimeClasspath
    useJUnitPlatform {
        includeTags("keepassxc")
    }
}

jacoco {
    toolVersion = libs.versions.jacoco.get()
}

tasks.jacocoTestReport {
    dependsOn(tasks.test)
    reports {
        xml.required = true
        html.required = true
    }
}
