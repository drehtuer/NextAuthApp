import org.gradle.api.artifacts.component.ModuleComponentIdentifier
import org.gradle.api.artifacts.result.ResolvedComponentResult
import org.gradle.api.artifacts.result.ResolvedDependencyResult
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    jacoco
}

android {
    namespace = "de.drehtuer.nextauth"
    // Compose needs the 37.1 APIs or later; minSdk and targetSdk stay at 37.
    compileSdk {
        version = release(37) { minorApiLevel = 2 }
    }
    buildToolsVersion = "37.0.0"

    defaultConfig {
        applicationId = "de.drehtuer.nextauth"
        minSdk = 37
        targetSdk = 37
        versionCode = 1
        versionName = "0.1.0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_21
        targetCompatibility = JavaVersion.VERSION_21
    }

    buildFeatures {
        compose = true
    }

    // The signing keys all apps share: "Android signing keys" in https://github.com/drehtuer/ansible-github. They are
    // read from the environment, so that they never enter the repository. Without them, the release build is unsigned
    // and the debug build has the key of the machine. See "Release build" in README.adoc.
    signingConfigs {
        for (key in listOf("debug", "release")) {
            val prefix = "ANDROID_${key.uppercase()}"
            val keystore = providers.environmentVariable("${prefix}_KEYSTORE_FILE").orNull
            if (keystore.isNullOrEmpty()) continue
            maybeCreate(key).apply {
                val password = providers.environmentVariable("${prefix}_KEYSTORE_PASSWORD").get()
                storeFile = rootProject.file(keystore)
                storePassword = password
                keyAlias = providers.environmentVariable("${prefix}_KEY_ALIAS").get()
                // A PKCS12 keystore has one password for the store and its keys.
                keyPassword = password
            }
        }
    }

    buildTypes {
        debug {
            enableUnitTestCoverage = true
        }
        release {
            signingConfig = signingConfigs.findByName("release")
        }
    }

    testCoverage {
        jacocoVersion = libs.versions.jacoco.get()
    }

    lint {
        abortOnError = true
        warningsAsErrors = true
        // Also lints :ui, so that a finding that only shows in the merged app is caught.
        checkDependencies = true
        // These only report that a newer version exists, which would fail a build that changed nothing.
        disable += setOf("NewerVersionAvailable", "GradleDependency", "AndroidGradlePluginVersion")
    }

    testOptions {
        unitTests.isIncludeAndroidResources = true
    }
}

kotlin {
    compilerOptions {
        jvmTarget = JvmTarget.JVM_21
    }
}

/** The groups of all modules in the app, for the test of the licence list. */
class ShippedGroups(@get:Input val groups: Provider<Set<String>>) : CommandLineArgumentProvider {
    override fun asArguments() =
        listOf("-Dde.drehtuer.nextauth.shippedGroups=${groups.get().sorted().joinToString(",")}")
}

fun groupsBelow(root: ResolvedComponentResult): Set<String> {
    val seen = mutableSetOf<ResolvedComponentResult>()
    val open = ArrayDeque(listOf(root))
    while (open.isNotEmpty()) {
        val component = open.removeFirst()
        if (seen.add(component)) {
            component.dependencies.filterIsInstance<ResolvedDependencyResult>().mapTo(open) { it.selected }
        }
    }
    return seen.mapNotNull { (it.id as? ModuleComponentIdentifier)?.group }.toSet()
}

val shippedGroups = ShippedGroups(
    // The Android plugin adds the configuration later.
    provider { configurations.getByName("releaseRuntimeClasspath") }
        .flatMap { it.incoming.resolutionResult.rootComponent }
        .map(::groupsBelow),
)

// Robolectric loads classes without a code source; JaCoCo skips those unless told otherwise.
tasks.withType<Test>().configureEach {
    jvmArgumentProviders += shippedGroups
    // Robolectric reads FileDescriptor internals through SharedSecrets, which Java 21 blocks by default.
    jvmArgs("--add-opens=java.base/jdk.internal.access=ALL-UNNAMED")
    configure<JacocoTaskExtension> {
        isIncludeNoLocationClasses = true
        excludes = listOf("jdk.internal.*")
    }
}

dependencies {
    implementation(project(":domain"))
    implementation(project(":vault"))
    implementation(project(":nextcloud"))
    implementation(project(":ui"))

    implementation(libs.activity.compose)
    implementation(libs.compose.foundation)
    implementation(libs.camera.camera2)
    implementation(libs.camera.compose)
    implementation(libs.camera.lifecycle)
    implementation(libs.zxing.core)

    testImplementation(testFixtures(project(":domain")))
    testImplementation(libs.junit4)
    testImplementation(libs.kotlin.test)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.robolectric)
    testImplementation(libs.androidx.test.core)
    testImplementation(libs.compose.ui.test.junit4)

    androidTestImplementation(libs.junit4)
    androidTestImplementation(libs.kotlin.test)
    androidTestImplementation(libs.androidx.test.core)
    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(libs.androidx.test.ext.junit)
    // For VaultOpeningTimeTest, which measures kotpass itself.
    androidTestImplementation(libs.kotpass)
    androidTestImplementation(libs.okio)
}
