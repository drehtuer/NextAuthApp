package de.drehtuer.nextauth.ui.lock

import de.drehtuer.nextauth.domain.lock.AccessResult
import de.drehtuer.nextauth.domain.lock.FingerprintSupport
import de.drehtuer.nextauth.domain.lock.MIN_PIN_LENGTH
import de.drehtuer.nextauth.domain.lock.PassphraseReason
import de.drehtuer.nextauth.domain.lock.PinProblem
import de.drehtuer.nextauth.domain.lock.QuickUnlock
import de.drehtuer.nextauth.domain.lock.QuickUnlockMethod
import de.drehtuer.nextauth.domain.sync.ServerCopy
import de.drehtuer.nextauth.domain.vault.DecodeProblem
import de.drehtuer.nextauth.ui.common.Notice
import de.drehtuer.nextauth.ui.vault.notice

/** Why quick unlock has to wait for the passphrase. */
internal val PassphraseReason.notice: Notice
    get() = Notice(
        "Enter your passphrase once",
        when (this) {
            PassphraseReason.TOO_MANY_ATTEMPTS ->
                "${QuickUnlock.MAX_ATTEMPTS} wrong PINs were entered. After this, your PIN works again."
            PassphraseReason.NEW_BIOMETRIC ->
                "A new fingerprint was added to this phone. To use the fingerprint again, set it up in the settings " +
                    "afterwards."
        },
    )

/** Why a method that is set up cannot be used at the moment. */
internal fun unavailableNotice(method: QuickUnlockMethod) = Notice(
    "The ${method.text} does not work right now",
    "The phone cannot check it at the moment. Your passphrase works.",
)

/** Why the user has to enter the passphrase instead of using quick unlock, or null if there is no reason to name. */
internal fun passphraseNotice(quickUnlock: QuickUnlock, isUnavailable: Boolean): Notice? {
    val reason = quickUnlock.passphraseReason
    return when {
        reason != null -> reason.notice
        isUnavailable -> unavailableNotice(quickUnlock.method)
        else -> null
    }
}

/** How the method is called where the user chooses it. */
internal val QuickUnlockMethod.title: String
    get() = when (this) {
        QuickUnlockMethod.FINGERPRINT -> "Fingerprint"
        QuickUnlockMethod.PIN -> "PIN"
        QuickUnlockMethod.NONE -> "Passphrase only"
    }

/** How a sentence names the method. */
internal val QuickUnlockMethod.text: String
    get() = when (this) {
        QuickUnlockMethod.FINGERPRINT -> "fingerprint"
        QuickUnlockMethod.PIN -> "PIN"
        QuickUnlockMethod.NONE -> "passphrase"
    }

/** What to tell after an attempt, or null if there is nothing to add to what the screen shows. */
internal val AccessResult.text: String?
    get() = when (this) {
        is AccessResult.PinRejected -> when (remainingAttempts) {
            // The screen names the reason for the passphrase.
            0 -> null
            1 -> "Wrong PIN. 1 try left, then you need your passphrase."
            else -> "Wrong PIN. $remainingAttempts tries left."
        }
        AccessResult.FingerprintRejected, AccessResult.Cancelled ->
            "No fingerprint recognised. Try again, or use your passphrase."
        AccessResult.NotAvailable, AccessResult.BiometricChanged, AccessResult.PassphraseNeeded -> null
        is AccessResult.Accepted -> null
    }

/** Why the vault on this phone does not open, although the passphrase may be right. Null if there is no such reason. */
internal val DecodeProblem.vaultNotice: Notice?
    get() = when (this) {
        DecodeProblem.WRONG_PASSPHRASE -> null
        DecodeProblem.DAMAGED, DecodeProblem.UNKNOWN_FORMAT -> Notice(
            "It cannot be opened",
            "The file on this phone is broken. Remove it here, then open your copy from Nextcloud or from a file.",
        )
        DecodeProblem.TOO_MUCH_MEMORY, DecodeProblem.TOO_SLOW -> notice
    }

/** What is lost with the vault, or null if everything is on Nextcloud. */
internal val ServerCopy.loss: Notice?
    get() = when (this) {
        ServerCopy.NONE -> Notice("No Nextcloud is connected", "This may be your only copy.")
        ServerCopy.OUTDATED ->
            Notice("This phone has changes that are not on Nextcloud", "They are lost with it.")
        ServerCopy.CURRENT -> null
    }

/** Why the fingerprint cannot be chosen, or null if it can. */
internal val FingerprintSupport.problemText: String?
    get() = when (this) {
        FingerprintSupport.AVAILABLE -> null
        FingerprintSupport.NOT_ENROLLED -> "Not available: no fingerprint is set up in Android’s settings."
        FingerprintSupport.NO_SENSOR -> "Not available: this phone has no suitable fingerprint sensor."
    }

internal val PinProblem.text: String
    get() = when (this) {
        PinProblem.TOO_SHORT -> "Use at least $MIN_PIN_LENGTH digits"
        PinProblem.NOT_ONLY_DIGITS -> "Use only the digits 0 to 9"
        PinProblem.DIFFERENT -> "The two PINs are different"
    }

/** Tells that [method] did not become the active one. */
internal fun notSetUpNotice(method: QuickUnlockMethod) = when (method) {
    QuickUnlockMethod.FINGERPRINT -> Notice(
        "The fingerprint was not set up",
        "It was cancelled or not recognised. You still unlock as before.",
    )
    else -> Notice("Not saved. Nothing has changed.", "You still unlock as before.")
}
