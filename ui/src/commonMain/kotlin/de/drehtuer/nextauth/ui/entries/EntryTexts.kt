package de.drehtuer.nextauth.ui.entries

import androidx.compose.runtime.Composable
import de.drehtuer.nextauth.domain.otp.OtpAlgorithm
import de.drehtuer.nextauth.domain.otp.OtpParameters
import de.drehtuer.nextauth.domain.vault.ChangeResult
import de.drehtuer.nextauth.domain.vault.EntryContent
import de.drehtuer.nextauth.domain.vault.EntryProblem
import de.drehtuer.nextauth.ui.common.Notice
import de.drehtuer.nextauth.ui.common.ProblemBanner
import de.drehtuer.nextauth.ui.common.SettingsChange
import de.drehtuer.nextauth.ui.common.VaultChange
import de.drehtuer.nextauth.ui.common.storageProblemText

internal val EntryProblem.text: String
    get() = when (this) {
        EntryProblem.NO_NAME -> "Enter a provider or an account"
        EntryProblem.INVALID_KEY -> "Not a valid key: it has only the letters A to Z and the digits 2 to 7"
        EntryProblem.INVALID_LINK -> "Begin with https:// or http://"
        EntryProblem.INVALID_PERIOD ->
            OtpParameters.SUPPORTED_PERIODS.run { "Enter $first to $last seconds" }
    }

/** Tells that a change of the vault was not saved, and why. */
internal val ChangeResult.failureNotice: Notice
    get() = Notice("Not saved. Nothing has changed.", storageProblemText(this == ChangeResult.STORAGE_FULL))

/** Tells if the last [change] was not saved, with a button for [onRepeat]. */
@Composable
internal fun FailureBanner(change: VaultChange, onRepeat: () -> Unit = change::tryAgain) {
    change.failure?.let { ProblemBanner(it.failureNotice, "Try again", onRepeat) }
}

/** Tells if the last [change] of the settings was not saved. */
@Composable
internal fun FailureBanner(change: SettingsChange) {
    if (change.hasFailed) ProblemBanner(ChangeResult.FAILED.failureNotice, "Try again", change::tryAgain)
}

internal val OtpAlgorithm.text: String
    get() = when (this) {
        OtpAlgorithm.SHA1 -> "SHA-1"
        OtpAlgorithm.SHA256 -> "SHA-256"
        OtpAlgorithm.SHA512 -> "SHA-512"
    }

/** How many entries there are, in words. */
internal fun entriesText(count: Int): String = if (count == 1) "1 entry" else "$count entries"

/** The provider and the account in one line. */
internal val EntryContent.name: String
    get() = listOf(provider, account).filter { it.isNotEmpty() }.joinToString(", ")

/** What the entry is called where there is room for only one name. */
internal val EntryContent.title: String get() = provider.ifEmpty { account }
