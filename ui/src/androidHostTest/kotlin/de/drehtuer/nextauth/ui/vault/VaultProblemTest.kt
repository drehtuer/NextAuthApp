package de.drehtuer.nextauth.ui.vault

import de.drehtuer.nextauth.domain.vault.DecodeProblem
import de.drehtuer.nextauth.domain.vault.PassphraseProblem
import kotlin.test.assertEquals
import org.junit.Test

class VaultProblemTest {
    @Test
    fun `every problem has its own text`() {
        val problems = PassphraseProblem.entries.map(VaultProblem::Passphrase) +
            DecodeProblem.entries.map(VaultProblem::NotOpened) +
            listOf(true, false).map(VaultProblem::NotSaved) +
            listOf(VaultProblem.NotConfirmed, VaultProblem.FileNotReadable)
        assertEquals(problems.size, problems.map { it.text }.distinct().size)
        assertEquals(
            "The passphrase needs at least 12 characters",
            VaultProblem.Passphrase(PassphraseProblem.TOO_SHORT).text,
        )
    }
}
