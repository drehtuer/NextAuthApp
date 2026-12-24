plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.android.kmp.library) apply false
    alias(libs.plugins.kotlin.jvm) apply false
    alias(libs.plugins.kotlin.multiplatform) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.compose.multiplatform) apply false
    alias(libs.plugins.ktlint) apply false
    alias(libs.plugins.detekt) apply false
    id("nextauth.module-rules") apply false
}

// Runs the unit tests of every module and writes their line and branch coverage as JaCoCo XML and HTML.
// SonarCloud reads the XML (sonar-project.properties):
//   domain, vault, nextcloud: build/reports/jacoco/test/
//   ui: build/reports/coverage/test/
//   app: build/reports/coverage/test/debug/
tasks.register("coverageReports") {
    group = "verification"
    description = "Runs the unit tests of all modules and writes their coverage reports."
    dependsOn(
        ":domain:jacocoTestReport",
        ":vault:jacocoTestReport",
        ":nextcloud:jacocoTestReport",
        ":ui:createAndroidHostTestCoverageReport",
        ":app:createDebugUnitTestCoverageReport",
    )
}

// ktlint checks the formatting of every module, detekt everything else in the Kotlin code. Android lint, for what only
// knows the platform, is configured in :app and :ui.
subprojects {
    apply(plugin = "nextauth.module-rules")
    apply(plugin = "org.jlleitschuh.gradle.ktlint")
    apply(plugin = "io.gitlab.arturbosch.detekt")

    dependencies {
        add("detektPlugins", rootProject.libs.detekt.formatting)
    }

    extensions.configure<io.gitlab.arturbosch.detekt.extensions.DetektExtension> {
        buildUponDefaultConfig = true
        parallel = true
        // All source sets, also those of :ui, which has no src/main.
        source.setFrom("src")
        config.setFrom(rootProject.file("config/detekt/detekt.yml"))
    }
}
