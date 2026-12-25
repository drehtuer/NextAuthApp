package de.drehtuer.nextauth.domain.lock

import de.drehtuer.nextauth.domain.vault.PassphraseHash
import de.drehtuer.nextauth.domain.vault.VaultSession

/** That the user has unlocked again. It counts until the app is locked. Only [UnlockAgain] creates it. */
class UnlockProof internal constructor(private val session: VaultSession) {
    internal fun isFor(session: VaultSession?) = session === this.session
}

sealed interface AgainResult {
    class Accepted(val proof: UnlockProof) : AgainResult

    /** A wrong passphrase is [AccessResult.PassphraseNeeded]. */
    data class Rejected(val reason: AccessResult) : AgainResult
}

/**
 * Asks the user of the unlocked app again before a single action, such as showing a key. It uses the same methods as
 * unlocking, and counts the same attempts.
 */
class UnlockAgain(private val lock: LockController, private val access: VaultAccess) {
    /** The active method and what is left of it. */
    val quickUnlock: QuickUnlock
        get() = (lock.state.value as? LockState.Unlocked)?.quickUnlock ?: QuickUnlock(QuickUnlockMethod.NONE)

    /** Checks a fingerprint or PIN. */
    suspend fun check(input: QuickUnlockInput): AgainResult {
        val session = lock.session.value
        val result = access.unlock(input)
        if (result is AccessResult.Accepted) return accept(session)
        lock.report(result)
        return AgainResult.Rejected(result)
    }

    /** Checks whether this is the passphrase of the open vault. Then the PIN can be used again. */
    suspend fun check(passphrase: String): AgainResult {
        val session = lock.session.value
        val hash = PassphraseHash.of(passphrase)
        if (hash != session?.currentHash) return AgainResult.Rejected(AccessResult.PassphraseNeeded)
        access.vaultOpened(hash)
        return accept(session)
    }

    /** Not if the app was locked while the input was checked. */
    private fun accept(session: VaultSession?): AgainResult {
        if (session == null || session !== lock.session.value) return AgainResult.Rejected(AccessResult.Cancelled)
        lock.dispatch(LockEvent.UnlockedAgain)
        return AgainResult.Accepted(UnlockProof(session))
    }
}
