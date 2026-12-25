package de.drehtuer.nextauth.ui.entries

import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import de.drehtuer.nextauth.domain.vault.Vault
import de.drehtuer.nextauth.domain.vault.VaultFolder
import de.drehtuer.nextauth.domain.vault.listedEntries
import de.drehtuer.nextauth.domain.vault.testEntry
import de.drehtuer.nextauth.domain.vault.testFolder
import de.drehtuer.nextauth.ui.TestPhone

/** An unlocked phone with "Work", which has "Customers" in it, and the empty folder "Family". */
internal fun phoneWithFolders(): TestPhone {
    val top = testFolder("NextAuth", parent = null)
    val work = testFolder("Work", top.id)
    val customers = testFolder("Customers", work.id)
    val folders = listOf(top, work, customers, testFolder("Family", top.id))
    val entries = listOf(
        testEntry("Airline", top.id),
        testEntry("Forum", top.id),
        testEntry("GitHub", work.id).run { copy(content = content.copy(favourite = true)) },
        testEntry("Shop", customers.id),
    )
    return TestPhone(Vault(folders, entries)).unlocked()
}

internal fun TestPhone.folder(name: String): VaultFolder = storedVault().folders.single { it.name == name }

/** The providers of the entries that are directly in the folder called [name]. */
internal fun TestPhone.providersIn(name: String): List<String> =
    storedVault().listedEntries().filter { it.folder == folder(name).id }.map { it.content.provider }

@OptIn(ExperimentalTestApi::class)
internal fun ComposeUiTest.tap(label: String) {
    onNodeWithContentDescription(label).performClick()
    waitForIdle()
}

@OptIn(ExperimentalTestApi::class)
internal fun ComposeUiTest.tapText(text: String) {
    onNodeWithText(text).performClick()
    waitForIdle()
}

@OptIn(ExperimentalTestApi::class)
internal fun ComposeUiTest.choose(menuItem: String) {
    tap("More")
    tapText(menuItem)
}
