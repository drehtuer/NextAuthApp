package de.drehtuer.nextauth.buildlogic

/**
 * What the modules may depend on, as documented in docs/architecture.adoc, "Building blocks".
 *
 * @property allowed for each module, the modules it may depend on
 * @property withoutAndroid the modules that must not depend on any Android library
 */
data class ModuleRules(val allowed: Map<String, Set<String>>, val withoutAndroid: Set<String>) {
    /**
     * Describes each rule that [module] breaks, or returns an empty list.
     *
     * @param modules the modules it depends on
     * @param libraries the groups of all libraries it depends on, also indirectly
     */
    fun violations(module: String, modules: Set<String>, libraries: Set<String>): List<String> {
        val allowedModules =
            allowed[module] ?: return listOf("$module is not in the module rules")
        val forbiddenModules = modules - allowedModules - module
        val androidLibraries = if (module in withoutAndroid) libraries.filter(::isAndroid) else emptyList()
        return forbiddenModules.sorted().map { "$module must not depend on $it" } +
            androidLibraries.sorted().map { "$module must not depend on Android, but uses $it" }
    }

    private fun isAndroid(group: String): Boolean = ANDROID_GROUPS.any { group == it || group.startsWith("$it.") }

    companion object {
        private val ANDROID_GROUPS =
            setOf("android", "androidx", "com.android", "com.google.android", "org.robolectric")

        val NEXT_AUTH =
            ModuleRules(
                allowed =
                mapOf(
                    ":domain" to emptySet(),
                    ":vault" to setOf(":domain"),
                    ":nextcloud" to setOf(":domain"),
                    ":ui" to setOf(":domain"),
                    ":app" to setOf(":domain", ":vault", ":nextcloud", ":ui"),
                ),
                withoutAndroid = setOf(":domain", ":vault", ":nextcloud"),
            )
    }
}
