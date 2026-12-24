package de.drehtuer.nextauth.buildlogic

import kotlin.test.assertEquals
import org.junit.jupiter.api.Test

class ModuleRulesTest {
    private val rules = ModuleRules.NEXT_AUTH

    @Test
    fun `accepts the documented dependencies of every module`() {
        rules.allowed.forEach { (module, modules) ->
            assertEquals(emptyList(), rules.violations(module, modules, setOf("org.jetbrains.kotlin")))
        }
    }

    @Test
    fun `reports every undocumented dependency between modules`() {
        assertEquals(
            listOf(":vault must not depend on :nextcloud", ":vault must not depend on :ui"),
            rules.violations(":vault", setOf(":domain", ":ui", ":nextcloud"), emptySet()),
        )
    }

    @Test
    fun `reports Android libraries in the modules without Android`() {
        for (module in listOf(":domain", ":vault", ":nextcloud")) {
            for (group in listOf("androidx.core", "com.google.android.material", "com.android.tools")) {
                assertEquals(
                    listOf("$module must not depend on Android, but uses $group"),
                    rules.violations(module, emptySet(), setOf(group, "com.squareup.okhttp3")),
                )
            }
        }
    }

    @Test
    fun `does not take a similar name for Android`() {
        assertEquals(emptyList(), rules.violations(":domain", emptySet(), setOf("androidxyz", "com.androider")))
    }

    @Test
    fun `accepts Android libraries in the Android modules`() {
        assertEquals(emptyList(), rules.violations(":ui", emptySet(), setOf("androidx.core")))
        assertEquals(emptyList(), rules.violations(":app", emptySet(), setOf("androidx.core")))
    }

    @Test
    fun `lets a module use itself, as its tests do`() {
        assertEquals(emptyList(), rules.violations(":domain", setOf(":domain"), emptySet()))
    }

    @Test
    fun `reports a module without rules`() {
        assertEquals(listOf(":new is not in the module rules"), rules.violations(":new", emptySet(), emptySet()))
    }
}
