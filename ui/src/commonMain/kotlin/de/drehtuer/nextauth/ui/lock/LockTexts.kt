package de.drehtuer.nextauth.ui.lock

import de.drehtuer.nextauth.domain.lock.AccessResult
import de.drehtuer.nextauth.domain.lock.FingerprintSupport
import de.drehtuer.nextauth.domain.lock.LockState
import de.drehtuer.nextauth.domain.lock.MIN_PIN_LENGTH
import de.drehtuer.nextauth.domain.lock.PassphraseReason
import de.drehtuer.nextauth.domain.lock.PinProblem
import de.drehtuer.nextauth.domain.lock.QuickUnlock
import de.drehtuer.nextauth.domain.sync.ServerCopy
import de.drehtuer.nextauth.domain.vault.DecodeProblem

internal val PassphraseReason.text: String
    get() = when (this) {
        PassphraseReason.TOO_MANY_ATTEMPTS ->
            "The PIN was wrong ${QuickUnlock.MAX_ATTEMPTS} times. Enter the passphrase to use it again."
        PassphraseReason.NEW_BIOMETRIC ->
            "The fingerprints of this phone have changed. Enter the passphrase, and then set up the fingerprint again."
    }

/** What to tell after an attempt, or null if there is nothing to add to what the screen shows. */
internal val AccessResult.text: String?
    get() = when (this) {
        is AccessResult.PinRejected -> when (remainingAttempts) {
            // The screen names the reason for the passphrase.
            0 -> null
            1 -> "Wrong PIN. 1 attempt is left"
            else -> "Wrong PIN. $remainingAttempts attempts are left"
        }
        AccessResult.FingerprintRejected -> "The fingerprint was not recognised"
        AccessResult.NotAvailable -> "This is not possible now. Use the passphrase"
        AccessResult.BiometricChanged, AccessResult.Cancelled, AccessResult.PassphraseNeeded -> null
        is AccessResult.Accepted -> null
    }

/** Why the vault did not open. It was opened on this phone before, so a wrong passphrase is just that. */
internal val LockState.Locked.problemText: String?
    get() = when (problem) {
        DecodeProblem.WRONG_PASSPHRASE -> "Wrong passphrase"
        DecodeProblem.DAMAGED, DecodeProblem.UNKNOWN_FORMAT ->
            "The vault is damaged and cannot be opened. You can remove it, and open a copy from Nextcloud or a file."
        DecodeProblem.TOO_MUCH_MEMORY -> "Opening the vault needs more memory than the phone gives the app"
        null -> null
    }

internal val ServerCopy.removalText: String
    get() = when (this) {
        ServerCopy.NONE -> "This phone is not connected with Nextcloud, so there may be no other copy."
        ServerCopy.OUTDATED -> "This phone has changes that are not on Nextcloud. They will be lost."
        ServerCopy.CURRENT -> "Everything is on Nextcloud."
    }

/** Why the fingerprint cannot be chosen, or null if it can. */
internal val FingerprintSupport.problemText: String?
    get() = when (this) {
        FingerprintSupport.AVAILABLE -> null
        FingerprintSupport.NOT_ENROLLED -> "Not available: no fingerprint is set up in the settings of the phone"
        FingerprintSupport.NO_SENSOR -> "Not available: the phone has no suitable sensor"
    }

internal val SetupProblem.text: String
    get() = when (this) {
        is SetupProblem.Pin -> when (problem) {
            PinProblem.TOO_SHORT -> "The PIN needs at least $MIN_PIN_LENGTH digits"
            PinProblem.NOT_ONLY_DIGITS -> "The PIN can only have digits"
            PinProblem.DIFFERENT -> "The two PINs differ"
        }
        SetupProblem.NotSetUp -> "This was not set up. Nothing has changed"
    }
