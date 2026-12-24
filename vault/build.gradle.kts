plugins {
    alias(libs.plugins.kotlin.jvm)
}

kotlin {
    jvmToolchain(21)
}

dependencies {
    api(project(":domain"))
    // The only module that knows kotpass, so it stays out of the API (design.md, D3).
    implementation(libs.kotpass)
}
