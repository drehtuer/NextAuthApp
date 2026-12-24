import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.android.kmp.library)
    alias(libs.plugins.compose.multiplatform)
    alias(libs.plugins.kotlin.compose)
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
    }

    // Not shipped. It is compiled to keep Android code out of the screens (design.md, D1).
    jvm()

    sourceSets {
        commonMain.dependencies {
            api(project(":domain"))
            implementation(libs.compose.foundation)
            implementation(libs.compose.material3)
        }
    }
}
