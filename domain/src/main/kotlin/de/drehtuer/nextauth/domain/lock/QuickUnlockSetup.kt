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

    /** Makes [input] the active method, or none if it is null. Returns why this failed, or null. */
    suspend fun choose(input: QuickUnlockInput?): KeyFailure? {
        val failure = lock.choose(input)
        // If this is not saved, the user is only asked once more.
        if (failure == null) settings.update { it.copy(isQuickUnlockChosen = true) }
        return failure
    }
}
