package de.drehtuer.nextauth.domain.lock

import de.drehtuer.nextauth.domain.vault.DecodeProblem

/** The ways to unlock the app without the passphrase, of which one is active. */
enum class QuickUnlockMethod { NONE, FINGERPRINT, PIN }

/** Why quick unlock cannot be used until the passphrase was entered. */
enum class PassphraseReason { TOO_MANY_ATTEMPTS, NEW_BIOMETRIC }

/** The active method. The [remainingAttempts] are those for the PIN. */
data class QuickUnlock(
    val method: QuickUnlockMethod,
    val remainingAttempts: Int = MAX_ATTEMPTS,
    val passphraseReason: PassphraseReason? = null,
) {
    val isUsable: Boolean get() = method != QuickUnlockMethod.NONE && passphraseReason == null

    companion object {
        const val MAX_ATTEMPTS = 5
    }
}

/** What the user can see and do. See "Lock" in docs/architecture.adoc. */
sealed interface LockState {
    data object NoVault : LockState

    /** The [problem] is that of the last attempt to open the vault. */
    data class Locked(val quickUnlock: QuickUnlock, val problem: DecodeProblem? = null) : LockState

    /** The passphrase was entered or quick unlock was accepted, and the key of the vault is derived. */
    data class Opening(val quickUnlock: QuickUnlock) : LockState

    data class Unlocked(val quickUnlock: QuickUnlock) : LockState

    companion object {
        fun start(hasVault: Boolean, quickUnlock: QuickUnlock): LockState =
            if (hasVault) Locked(quickUnlock) else NoVault
    }
}

sealed interface LockEvent {
    /** The first vault was created, or opened from elsewhere, and is stored on the phone. */
    data object VaultStored : LockEvent

    data object PassphraseEntered : LockEvent

    /** The fingerprint or PIN was right. */
    data object QuickUnlockAccepted : LockEvent

    /** The user has entered the passphrase again while the app was unlocked. */
    data object PassphraseConfirmed : LockEvent

    data class PinRejected(val remainingAttempts: Int) : LockEvent

    /** A biometric was added on the phone, so that the old key no longer works. */
    data object BiometricChanged : LockEvent

    data object VaultOpened : LockEvent

    data class OpeningFailed(val problem: DecodeProblem) : LockEvent

    /** The user has set up another method, or the same one again. */
    data class QuickUnlockChosen(val method: QuickUnlockMethod) : LockEvent

    data object LockRequested : LockEvent

    data object BackgroundTimeExceeded : LockEvent

    data object VaultRemoved : LockEvent
}

/** The state after [event]. Events that do not fit the state are ignored. */
fun LockState.after(event: LockEvent): LockState = when (this) {
    LockState.NoVault -> when (event) {
        LockEvent.VaultStored -> LockState.Unlocked(QuickUnlock(QuickUnlockMethod.NONE))
        else -> this
    }

    is LockState.Locked -> afterInLocked(event)

    is LockState.Opening -> when (event) {
        LockEvent.VaultOpened -> LockState.Unlocked(quickUnlock.afterOpening())
        is LockEvent.OpeningFailed -> LockState.Locked(quickUnlock, event.problem)
        else -> this
    }

    is LockState.Unlocked -> afterInUnlocked(event)
}

private fun LockState.Locked.afterInLocked(event: LockEvent): LockState = when (event) {
    LockEvent.PassphraseEntered -> LockState.Opening(quickUnlock)
    LockEvent.VaultRemoved -> LockState.NoVault
    LockEvent.QuickUnlockAccepted -> if (quickUnlock.isUsable) LockState.Opening(quickUnlock) else this
    is LockEvent.PinRejected, LockEvent.BiometricChanged -> {
        val after = quickUnlock.afterFailure(event)
        if (after == quickUnlock) this else LockState.Locked(after)
    }
    else -> this
}

private fun LockState.Unlocked.afterInUnlocked(event: LockEvent): LockState = when (event) {
    LockEvent.LockRequested, LockEvent.BackgroundTimeExceeded -> LockState.Locked(quickUnlock)
    is LockEvent.QuickUnlockChosen -> LockState.Unlocked(QuickUnlock(event.method))
    // From unlocking again for a single action.
    LockEvent.PassphraseConfirmed -> LockState.Unlocked(quickUnlock.afterOpening())
    LockEvent.QuickUnlockAccepted -> if (quickUnlock.isUsable) {
        LockState.Unlocked(
            quickUnlock.afterOpening(),
        )
    } else {
        this
    }
    is LockEvent.PinRejected, LockEvent.BiometricChanged -> LockState.Unlocked(quickUnlock.afterFailure(event))
    else -> this
}

/** What is left of a usable method after an attempt that failed. Others do not change. */
private fun QuickUnlock.afterFailure(event: LockEvent): QuickUnlock = when {
    !isUsable -> this
    event is LockEvent.PinRejected && method == QuickUnlockMethod.PIN -> afterRejection(event.remainingAttempts)
    event == LockEvent.BiometricChanged && method == QuickUnlockMethod.FINGERPRINT ->
        copy(passphraseReason = PassphraseReason.NEW_BIOMETRIC)
    else -> this
}

private fun QuickUnlock.afterRejection(remainingAttempts: Int) = copy(
    remainingAttempts = remainingAttempts,
    passphraseReason = PassphraseReason.TOO_MANY_ATTEMPTS.takeIf { remainingAttempts == 0 },
)

/** The PIN works again. The fingerprint has to be set up again after a biometric was added. */
private fun QuickUnlock.afterOpening() =
    if (passphraseReason == PassphraseReason.NEW_BIOMETRIC) this else QuickUnlock(method)
