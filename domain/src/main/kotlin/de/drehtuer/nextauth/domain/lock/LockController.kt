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
    start: LockState,
    private val now: () -> Instant,
) {
    private val mutex = Mutex()
    private val current = MutableStateFlow(start)
    private val currentSession = MutableStateFlow<VaultSession?>(null)

    val state: StateFlow<LockState> = current.asStateFlow()

    /** The open vault, or null while the app is locked or has none. */
    val session: StateFlow<VaultSession?> = currentSession.asStateFlow()

    /** Creates an empty vault. The [passphrase] has to be checked with `checkNewPassphrase` before. */
    suspend fun create(passphrase: String): FirstVaultResult = withoutVault {
        storeFirst(Vault.empty(UUID.randomUUID(), now()), PassphraseHash.of(passphrase))
    }

    /** Makes a copy of the KeePass [file] the vault of this phone. It is written anew, so that it is always KDBX 4. */
    suspend fun openFile(file: ByteArray, passphrase: String): FirstVaultResult = withoutVault {
        val hash = PassphraseHash.of(passphrase)
        when (val result = store.decode(file, hash)) {
            is DecodeResult.Failed -> FirstVaultResult.NotOpened(result.problem)
            is DecodeResult.Opened -> storeFirst(result.vault, hash)
        }
    }

    private suspend fun storeFirst(vault: Vault, hash: PassphraseHash): FirstVaultResult {
        val result = store.save(vault, hash)
        if (result != StoreResult.STORED) return FirstVaultResult.NotSaved(result == StoreResult.STORAGE_FULL)
        currentSession.value = opener.opened(vault, hash)
        dispatch(LockEvent.VaultStored)
        return FirstVaultResult.Stored
    }

    /** Never replaces a vault, whatever the caller does. */
    private suspend fun withoutVault(store: suspend () -> FirstVaultResult): FirstVaultResult = alone {
        if (state.value == LockState.NoVault) store() else FirstVaultResult.NotSaved(isStorageFull = false)
    }

    private suspend fun <T> alone(action: suspend () -> T): T =
        withContext(NonCancellable) { mutex.withLock { action() } }

    private fun dispatch(event: LockEvent) = current.update { it.after(event) }
}
