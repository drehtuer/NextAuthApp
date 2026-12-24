plugins {
    `kotlin-dsl`
    alias(libs.plugins.ktlint)
    alias(libs.plugins.detekt)
}

kotlin {
    jvmToolchain(21)
}

gradlePlugin {
    plugins.register("moduleRules") {
        id = "nextauth.module-rules"
        implementationClass = "de.drehtuer.nextauth.buildlogic.ModuleRulesPlugin"
    }
}

detekt {
    buildUponDefaultConfig = true
    config.setFrom("../config/detekt/detekt.yml")
}

dependencies {
    detektPlugins(libs.detekt.formatting)

    testImplementation(platform(libs.junit5.bom))
    testImplementation(libs.junit5.jupiter)
    testImplementation(kotlin("test"))
    testImplementation(gradleTestKit())
    testRuntimeOnly(libs.junit5.launcher)
}

tasks.test {
    useJUnitPlatform()
}
