package de.drehtuer.nextauth.nextcloud

import kotlin.test.Test
import kotlin.test.assertEquals

/** Shows that the test stack of this module works. Goes away with the first real test. */
class TestStackTest {
    @Test
    fun `tests of this module run`() {
        assertEquals("nextcloud", javaClass.packageName.substringAfterLast('.'))
    }
}
