package de.drehtuer.nextauth.domain.lock

import de.drehtuer.nextauth.domain.vault.PassphraseHash

/**
 * Asks the user of the unlocked app again before a single action, such as showing a key. It uses the same methods as
 * unlocking, and counts the same attempts.
 */
class UnlockAgain(private val lock: LockController, private val access: VaultAccess) {
    /** The active method and what is left of it. */
    val quickUnlock: QuickUnlock
        get() = (lock.state.value as? LockState.Unlocked)?.quickUnlock ?: QuickUnlock(QuickUnlockMethod.NONE)

    /** Checks a fingerprint or PIN. Null if it was accepted. */
    suspend fun check(input: QuickUnlockInput): AccessResult? {
        val result = access.unlock(input)
        lock.report(result)
        return result.takeUnless { it is AccessResult.Accepted }
    }

    /** Whether this is the passphrase of the open vault. Then the PIN can be used again. */
    suspend fun check(passphrase: String): Boolean {
        val hash = PassphraseHash.of(passphrase)
        if (hash != lock.session.value?.currentHash) return false
        access.vaultOpened(hash)
        lock.dispatch(LockEvent.PassphraseConfirmed)
        return true
    }
}
