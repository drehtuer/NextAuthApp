package de.drehtuer.nextauth.buildlogic

import java.io.File
import kotlin.test.assertContains
import kotlin.test.assertEquals
import org.gradle.testkit.runner.BuildResult
import org.gradle.testkit.runner.GradleRunner
import org.gradle.testkit.runner.TaskOutcome
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir

/** Runs the plugin in a small build with two modules. */
class ModuleRulesPluginTest {
    @TempDir
    lateinit var root: File

    @BeforeEach
    fun `create the build`() {
        write("settings.gradle.kts", """include(":domain", ":vault")""")
        module("domain", "")
        module("vault", """implementation(project(":domain"))""")
        write("repo/androidx/core/core/1.0/core-1.0.jar", "")
        write(
            "repo/androidx/core/core/1.0/core-1.0.pom",
            """
            <project>
                <modelVersion>4.0.0</modelVersion>
                <groupId>androidx.core</groupId>
                <artifactId>core</artifactId>
                <version>1.0</version>
            </project>
            """.trimIndent(),
        )
    }

    @Test
    fun `passes as part of check for allowed dependencies`() {
        val result = gradle("check").build()

        assertEquals(TaskOutcome.SUCCESS, result.task(":domain:checkModuleRules")?.outcome)
        assertEquals(TaskOutcome.SUCCESS, result.task(":vault:checkModuleRules")?.outcome)
    }

    @Test
    fun `fails for a dependency on a module that is not allowed`() {
        module("vault", "")
        module("domain", """implementation(project(":vault"))""")

        assertContains(failure().output, ":domain must not depend on :vault")
    }

    @Test
    fun `fails for an Android library`() {
        module("domain", """implementation("androidx.core:core:1.0")""")

        assertContains(failure().output, ":domain must not depend on Android, but uses androidx.core")
    }

    @Test
    fun `fails for an Android library that only the tests use`() {
        module("domain", """testImplementation("androidx.core:core:1.0")""")

        assertContains(failure().output, ":domain must not depend on Android, but uses androidx.core")
    }

    private fun failure(): BuildResult = gradle("checkModuleRules").buildAndFail()

    private fun gradle(task: String): GradleRunner = GradleRunner
        .create()
        .withProjectDir(root)
        .withPluginClasspath()
        .withArguments(task, "--configuration-cache", "--offline")

    private fun module(name: String, dependency: String) = write(
        "$name/build.gradle.kts",
        """
        plugins {
            `java-library`
            id("nextauth.module-rules")
        }
        repositories { maven(rootDir.resolve("repo")) }
        dependencies { $dependency }
        """.trimIndent(),
    )

    private fun write(path: String, text: String) = root.resolve(path).apply { parentFile.mkdirs() }.writeText(text)
}
