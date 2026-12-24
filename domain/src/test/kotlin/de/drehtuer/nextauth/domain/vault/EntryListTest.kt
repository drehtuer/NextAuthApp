package de.drehtuer.nextauth.domain.vault

import kotlin.test.assertEquals
import org.junit.jupiter.api.Test

class EntryListTest {
    private val top = testFolder("NextAuth", parent = null)
    private val bin = testFolder("Recycle bin", top.id)
    private val inBin = testFolder("Old", bin.id)
    private val work = testFolder("Work", top.id)

    private fun Vault.names() = listedEntries().map { "${it.content.provider} ${it.content.account}" }

    @Test
    fun `lists the entries of all folders by provider and account`() {
        val entries = listOf(
            testEntry("github", work.id).withAccount("bob"),
            testEntry("Zoo", top.id).withAccount("a"),
            testEntry("GitHub", top.id).withAccount("Alice"),
        )
        assertEquals(listOf("GitHub Alice", "github bob", "Zoo a"), Vault(listOf(top, work), entries).names())
    }

    @Test
    fun `leaves out the recycle bin with its folders`() {
        val entries = listOf(testEntry("A", bin.id), testEntry("B", inBin.id), testEntry("C", top.id))
        val vault = Vault(listOf(top, bin, inBin), entries.map { it.withAccount("x") })
        assertEquals(listOf("C x"), vault.copy(recycleBin = RecycleBin(bin.id, TEST_TIME)).names())
        assertEquals(listOf("A x", "B x", "C x"), vault.names())
    }

    private fun VaultEntry.withAccount(account: String) = copy(content = content.copy(account = account))
}
