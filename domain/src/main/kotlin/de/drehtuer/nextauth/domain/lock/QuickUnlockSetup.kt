package de.drehtuer.nextauth.domain.lock

import de.drehtuer.nextauth.domain.settings.AppSettings

/**
 * The user's choice of the method for quick unlock.
 *
 * @param fingerprint whether the fingerprint can be chosen now
 */
class QuickUnlockSetup(
    private val lock: LockController,
    private val settings: AppSettings,
    val fingerprint: () -> FingerprintSupport,
) {
    /** Whether the user has ever chosen on this phone. Until then, the app asks after each unlocking. */
    val isChosen: Boolean get() = settings.current.value.isQuickUnlockChosen

    /**
     * Whether the user has to unlock again before choosing. Otherwise, whoever holds the unlocked phone could give
     * themselves a way in. The first choice follows the passphrase, so it does not ask once more.
     */
    val needsUnlock: Boolean
        get() {
            val state = lock.state.value as? LockState.Unlocked ?: return false
            return isChosen || state.quickUnlock.method != QuickUnlockMethod.NONE
        }

    /**
     * Makes [input] the active method, or none if it is null. Returns why this failed, or null.
     *
     * @param proof that the user has unlocked again, if [needsUnlock]
     */
    suspend fun choose(input: QuickUnlockInput?, proof: UnlockProof?): KeyFailure? {
        if (needsUnlock && proof?.isFor(lock.session.value) != true) return KeyFailure.REJECTED
        val failure = lock.choose(input)
        // If this is not saved, the user is only asked once more.
        if (failure == null) settings.update { it.copy(isQuickUnlockChosen = true) }
        return failure
    }
}
