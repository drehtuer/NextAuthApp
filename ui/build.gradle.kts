import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.android.kmp.library)
    alias(libs.plugins.compose.multiplatform)
    alias(libs.plugins.kotlin.compose)
    jacoco
}

kotlin {
    jvmToolchain(21)

    android {
        namespace = "de.drehtuer.nextauth.ui"
        compileSdk {
            version = release(37) { minorApiLevel = 2 }
        }
        buildToolsVersion = "37.0.0"
        minSdk = 37
        compilerOptions {
            jvmTarget = JvmTarget.JVM_21
        }
        lint {
            abortOnError = true
            warningsAsErrors = true
            // These only report that a newer version exists, which would fail a build that changed nothing.
            disable += setOf("NewerVersionAvailable", "GradleDependency", "AndroidGradlePluginVersion")
        }
        // For the icons in composeResources.
        androidResources { enable = true }
        // The screens are tested here, on the JVM with Robolectric.
        withHostTest {
            isIncludeAndroidResources = true
            enableCoverage = true
        }
        testCoverage {
            jacocoVersion = libs.versions.jacoco.get()
        }
    }

    // Not shipped. It is compiled to keep Android code out of the screens (design.md, D1).
    jvm()

    sourceSets {
        commonMain.dependencies {
            api(project(":domain"))
            implementation(libs.compose.components.resources)
            implementation(libs.compose.foundation)
            implementation(libs.compose.material3)
        }
        getByName("androidHostTest").dependencies {
            implementation(project.dependencies.testFixtures(project(":domain")))
            implementation(libs.junit4)
            implementation(libs.kotlin.test)
            implementation(libs.kotlinx.coroutines.test)
            implementation(libs.robolectric)
            implementation(libs.androidx.test.core)
            implementation(libs.compose.ui.test.junit4)
        }
    }
}

compose.resources {
    packageOfResClass = "de.drehtuer.nextauth.ui.icons"
}

// Robolectric loads classes without a code source; JaCoCo skips those unless told otherwise.
tasks.withType<Test>().configureEach {
    // Robolectric reads FileDescriptor internals through SharedSecrets, which Java 21 blocks by default.
    jvmArgs("--add-opens=java.base/jdk.internal.access=ALL-UNNAMED")
    configure<JacocoTaskExtension> {
        isIncludeNoLocationClasses = true
        excludes = listOf("jdk.internal.*")
    }
}
