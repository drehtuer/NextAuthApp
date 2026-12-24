package de.drehtuer.nextauth.buildlogic

import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.api.artifacts.ProjectDependency
import org.gradle.api.artifacts.component.ModuleComponentIdentifier

/** Adds the task `checkModuleRules` to a module, and to its `check`. */
class ModuleRulesPlugin : Plugin<Project> {
    override fun apply(project: Project) {
        val task =
            project.tasks.register("checkModuleRules", CheckModuleRulesTask::class.java) {
                group = "verification"
                description = "Checks that the module depends only on what docs/architecture.adoc allows."
                module.set(project.path)
                modules.set(project.provider { project.moduleDependencies() })
                project.configurations
                    .matching { it.isCanBeResolved && it.name in CLASSPATHS }
                    .forEach { classpath ->
                        libraries.addAll(
                            classpath.incoming.artifacts.resolvedArtifacts.map { artifacts ->
                                artifacts
                                    .map { it.id.componentIdentifier }
                                    .filterIsInstance<ModuleComponentIdentifier>()
                                    .map { it.group }
                            },
                        )
                    }
            }
        project.tasks.matching { it.name == "check" }.configureEach { dependsOn(task) }
    }

    private fun Project.moduleDependencies(): Set<String> = configurations
        .flatMap { it.dependencies }
        .filterIsInstance<ProjectDependency>()
        .map { it.path }
        .toSet()

    private companion object {
        /** Those of the JVM modules. For the Android modules, only the modules they depend on are restricted. */
        val CLASSPATHS = setOf("compileClasspath", "runtimeClasspath", "testCompileClasspath", "testRuntimeClasspath")
    }
}
