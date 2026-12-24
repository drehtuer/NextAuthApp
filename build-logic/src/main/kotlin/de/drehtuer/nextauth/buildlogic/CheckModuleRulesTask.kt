package de.drehtuer.nextauth.buildlogic

import org.gradle.api.DefaultTask
import org.gradle.api.GradleException
import org.gradle.api.provider.Property
import org.gradle.api.provider.SetProperty
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.TaskAction
import org.gradle.work.DisableCachingByDefault

/** Fails if a module breaks [ModuleRules.NEXT_AUTH]. */
@DisableCachingByDefault(because = "It only compares a few names")
abstract class CheckModuleRulesTask : DefaultTask() {
    @get:Input
    abstract val module: Property<String>

    @get:Input
    abstract val modules: SetProperty<String>

    @get:Input
    abstract val libraries: SetProperty<String>

    @TaskAction
    fun check() {
        val violations = ModuleRules.NEXT_AUTH.violations(module.get(), modules.get(), libraries.get())
        if (violations.isNotEmpty()) {
            throw GradleException((violations + REFERENCE).joinToString("\n"))
        }
    }

    private companion object {
        const val REFERENCE = "See \"Building blocks\" in docs/architecture.adoc."
    }
}
