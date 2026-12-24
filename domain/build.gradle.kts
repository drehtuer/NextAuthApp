plugins {
    alias(libs.plugins.kotlin.jvm)
    // What :vault, :ui and :app also need for their tests: fakes and the contract tests of the ports.
    `java-test-fixtures`
    jacoco
}

kotlin {
    jvmToolchain(21)
}

dependencies {
    api(libs.kotlinx.coroutines.core)

    testFixturesImplementation(platform(libs.junit5.bom))
    testFixturesImplementation(libs.junit5.jupiter)
    testFixturesImplementation(libs.kotlin.test)

    testImplementation(platform(libs.junit5.bom))
    testImplementation(libs.junit5.jupiter)
    testImplementation(libs.kotlin.test)
    testImplementation(libs.kotlinx.coroutines.test)
    testRuntimeOnly(libs.junit5.launcher)
}

tasks.test {
    useJUnitPlatform()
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
