package de.drehtuer.nextauth

import de.drehtuer.nextauth.ui.settings.libraryOf
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import org.junit.Test

class LibrariesTest {
    /** The build passes the groups of all modules that are in the app. */
    private val groups = System.getProperty("de.drehtuer.nextauth.shippedGroups").orEmpty().split(",")

    @Test
    fun `the licence list names every library in the app`() {
        assertTrue("app.keemobile" in groups, "$groups")
        assertEquals(emptyList(), groups.filter { libraryOf(it) == null })
    }
}
