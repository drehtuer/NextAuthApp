package de.drehtuer.nextauth.domain.lock

import de.drehtuer.nextauth.domain.vault.DecodeProblem
import de.drehtuer.nextauth.domain.vault.DecodeResult
import de.drehtuer.nextauth.domain.vault.PassphraseHash
import de.drehtuer.nextauth.domain.vault.StoreResult
import de.drehtuer.nextauth.domain.vault.Vault
import de.drehtuer.nextauth.domain.vault.VaultSession
import de.drehtuer.nextauth.domain.vault.VaultStore
import java.util.UUID
import kotlin.time.Instant
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/** The outcome of creating the first vault of this phone, or of opening it from elsewhere. */
sealed interface FirstVaultResult {
    data object Stored : FirstVaultResult

    /** The file cannot be opened, and is not used. */
    data class NotOpened(val problem: DecodeProblem) : FirstVaultResult

    data class NotSaved(val isStorageFull: Boolean) : FirstVaultResult
}

/**
 * Runs the lock state machine, and owns the [session] of the open vault. It belongs to the process, which has a single
 * instance. What was started is finished even if the caller is cancelled.
 */
class LockController(
    private val store: VaultStore,
    private val opener: VaultOpener,
    private val access: VaultAccess,
    private val removal: VaultRemoval,
    hasVault: Boolean,
    private val now: () -> Instant,
) {
    private val mutex = Mutex()
    private val current = MutableStateFlow(LockState.start(hasVault, access.quickUnlock()))

    /** Only for the functions in this file. */
    internal val currentSession = MutableStateFlow<VaultSession?>(null)

    val state: StateFlow<LockState> = current.asStateFlow()

    /** The open vault, or null while the app is locked or has none. */
    val session: StateFlow<VaultSession?> = currentSession.asStateFlow()

    /** Creates an empty vault. The [passphrase] has to be checked with `checkNewPassphrase` before. */
    suspend fun create(passphrase: String): FirstVaultResult = mutex.alone {
        ifNoVault {
            storeFirst(Vault.empty(UUID.randomUUID(), now()), PassphraseHash.of(passphrase))
        }
    }

    /** Makes a copy of the KeePass [file] the vault of this phone. It is written anew, so that it is always KDBX 4. */
    suspend fun openFile(file: ByteArray, passphrase: String): FirstVaultResult = mutex.alone {
        ifNoVault {
            val hash = PassphraseHash.of(passphrase)
            when (val result = store.decode(file, hash)) {
                is DecodeResult.Failed -> FirstVaultResult.NotOpened(result.problem)
                is DecodeResult.Opened -> storeFirst(result.vault, hash)
            }
        }
    }

    /** Opens the vault with the [passphrase]. Why this failed is in the [state]. */
    suspend fun unlock(passphrase: String) = mutex.alone {
        open(LockEvent.PassphraseEntered) { opener.open(PassphraseHash.of(passphrase)) }
    }

    /** Opens the vault if [input] is right. Null if the input was accepted. */
    suspend fun unlock(input: QuickUnlockInput): AccessResult? {
        // Not within the lock of the mutex, because this waits for the user.
        val result = access.unlock(input)
        if (result is AccessResult.Accepted) {
            mutex.alone { open(LockEvent.QuickUnlockAccepted) { opener.open(result.hashes) } }
        } else {
            report(result)
        }
        return result.takeUnless { it is AccessResult.Accepted }
    }

    /**
     * Makes [input] the active method for quick unlock, or none if it is null. Returns why this failed, or null. Then
     * the method before stays active. [QuickUnlockSetup] decides whether the user may do this now.
     */
    internal suspend fun choose(input: QuickUnlockInput?): KeyFailure? {
        val hash = session.value?.currentHash ?: return KeyFailure.NOT_AVAILABLE
        val failure = access.choose(input, hash)
        if (failure == null) dispatch(LockEvent.QuickUnlockChosen(input?.method ?: QuickUnlockMethod.NONE))
        return failure
    }

    /** Hides the vault at once, because of [reason]. */
    fun lock(reason: LockEvent = LockEvent.LockRequested) {
        if (state.value !is LockState.Unlocked) return
        currentSession.value?.lock()
        currentSession.value = null
        dispatch(reason)
    }

    /** Removes the locked vault from this phone. False if this failed, and then it can be repeated. */
    suspend fun remove(): Boolean = mutex.alone {
        val isRemoved = state.value is LockState.Locked && removal.remove()
        if (isRemoved) dispatch(LockEvent.VaultRemoved)
        isRemoved
    }

    private suspend fun open(reason: LockEvent, open: suspend () -> OpenResult) {
        dispatch(reason)
        if (state.value !is LockState.Opening) return
        when (val result = open()) {
            is OpenResult.Failed -> dispatch(LockEvent.OpeningFailed(result.problem))
            is OpenResult.Opened -> {
                currentSession.value = result.session
                dispatch(LockEvent.VaultOpened)
            }
        }
    }

    private suspend fun storeFirst(vault: Vault, hash: PassphraseHash): FirstVaultResult {
        val result = store.save(vault, hash)
        if (result != StoreResult.STORED) return FirstVaultResult.NotSaved(result == StoreResult.STORAGE_FULL)
        currentSession.value = opener.opened(vault, hash)
        dispatch(LockEvent.VaultStored)
        return FirstVaultResult.Stored
    }

    internal fun dispatch(event: LockEvent) = current.update { it.after(event) }
}

/** Continues with the [session] of a vault that was stored on this phone elsewhere, while the phone had none. */
internal fun LockController.takeOver(session: VaultSession) {
    if (state.value != LockState.NoVault) return
    currentSession.value = session
    dispatch(LockEvent.VaultStored)
}

/** Tells the state machine what a failed attempt has changed. */
internal fun LockController.report(result: AccessResult) = when (result) {
    is AccessResult.PinRejected -> dispatch(LockEvent.PinRejected(result.remainingAttempts))
    AccessResult.BiometricChanged -> dispatch(LockEvent.BiometricChanged)
    else -> Unit
}

/** Never replaces a vault, whatever the caller does. */
private suspend fun LockController.ifNoVault(store: suspend () -> FirstVaultResult): FirstVaultResult =
    if (state.value == LockState.NoVault) store() else FirstVaultResult.NotSaved(isStorageFull = false)

private suspend fun <T> Mutex.alone(action: suspend () -> T): T = withContext(NonCancellable) { withLock { action() } }
