package de.drehtuer.nextauth.ui.entries

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import de.drehtuer.nextauth.domain.otp.OtpKey
import de.drehtuer.nextauth.domain.otp.OtpParameters
import de.drehtuer.nextauth.domain.vault.Vault
import de.drehtuer.nextauth.domain.vault.VaultEntry
import de.drehtuer.nextauth.domain.vault.testEntry
import de.drehtuer.nextauth.domain.vault.testFolder
import de.drehtuer.nextauth.ui.TestPhone
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

/** The key of the test vectors of RFC 6238. Its code at 59 seconds is 287082, and 081804 at 1111111109. */
private val parameters = OtpParameters(OtpKey("12345678901234567890".encodeToByteArray()))

/** An unlocked phone, 30 seconds before the codes change, or 30 of the 60 seconds of "Slow". */
internal fun phoneWithEntries(): TestPhone {
    val top = testFolder("NextAuth", parent = null)
    fun entry(provider: String, parameters: OtpParameters?): VaultEntry =
        testEntry(provider, top.id).run { copy(content = content.copy(parameters = parameters)) }

    val entries = listOf(
        entry("GitHub", parameters),
        entry("Slow", parameters.copy(period = 60)),
        entry("Long", parameters.copy(digits = 8)),
        entry("Password", parameters = null),
    )
    return TestPhone(Vault(listOf(top), entries)).unlocked().apply { time = Instant.fromEpochSeconds(30) }
}

@OptIn(ExperimentalTestApi::class)
internal fun ComposeUiTest.entryNamed(name: String) = onNode(
    // The entry with the visible code has a text in place of the description.
    (hasContentDescription(name, substring = true) or hasText(name, substring = true)) and
        hasClickAction() and !hasContentDescription("Details", substring = true),
)

/** What a screen reader says for the entry. */
@OptIn(ExperimentalTestApi::class)
internal fun ComposeUiTest.spoken(name: String) = entryNamed(name).fetchSemanticsNode().config.run {
    getOrNull(SemanticsProperties.ContentDescription)?.single() ?: this[SemanticsProperties.Text].single().text
}

/** Lets the time on the [phone] go on. */
@OptIn(ExperimentalTestApi::class)
internal fun ComposeUiTest.pass(phone: TestPhone, seconds: Int) {
    phone.time += seconds.seconds
    mainClock.advanceTimeBy(500)
    waitForIdle()
}
