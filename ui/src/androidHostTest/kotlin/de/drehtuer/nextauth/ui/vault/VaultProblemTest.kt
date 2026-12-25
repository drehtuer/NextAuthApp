package de.drehtuer.nextauth.ui.vault

import de.drehtuer.nextauth.domain.vault.DecodeProblem
import kotlin.test.assertEquals
import org.junit.Test

class VaultProblemTest {
    @Test
    fun `every problem has its own text`() {
        val notices = DecodeProblem.entries.map { VaultProblem.NotOpened(it).notice } +
            listOf(true, false).map { VaultProblem.NotSaved(it).notice } + VaultProblem.FileNotReadable.notice
        assertEquals(notices.size, notices.distinct().size)
        assertEquals("This file is damaged", DecodeProblem.DAMAGED.notice.title)
    }
}
