package de.drehtuer.nextauth.storage

import de.drehtuer.nextauth.domain.vault.StoreResult
import de.drehtuer.nextauth.domain.vault.VaultFiles
import java.io.File
import java.io.IOException

/** The vault in [directory], the app's private storage. */
class PrivateVaultFiles(private val directory: File, private val operations: FileOperations = StorageOperations) :
    VaultFiles {
    private val vault = directory.resolve("auth.kdbx")
    private val previous = directory.resolve("auth.kdbx.previous")
    private val temporary = directory.resolve("auth.kdbx.new")

    override fun exists(): Boolean = vault.exists() || previous.exists()

    override fun read(): ByteArray? = vault.readOrNull()

    override fun readPrevious(): ByteArray? = previous.readOrNull()

    /**
     * At every moment, `auth.kdbx` is a complete version. The previous copy is therefore written as a file of its own
     * instead of renaming `auth.kdbx`, which would be missing for a moment then.
     */
    override fun replace(file: ByteArray): StoreResult = store {
        read()?.let { operations.replace(previous, temporary, it) }
        operations.replace(vault, temporary, file)
    }

    override fun restorePrevious(): StoreResult = store {
        operations.replace(vault, temporary, previous.readBytes())
    }

    private fun store(write: () -> Unit): StoreResult = try {
        write()
        flush()
        StoreResult.STORED
    } catch (failure: IOException) {
        // Does not throw. A rest that cannot be deleted is overwritten by the next save.
        temporary.delete()
        if (failure.message.orEmpty().contains(NO_SPACE)) StoreResult.STORAGE_FULL else StoreResult.FAILED
    }

    /** The previous copy goes first, so that none with the old passphrase remains beside the new version. */
    override fun replaceAll(file: ByteArray): StoreResult = store {
        operations.delete(previous)
        operations.flush(directory)
        operations.replace(vault, temporary, file)
    }

    override fun delete(): Boolean = delete(temporary, previous, vault)

    private fun delete(vararg files: File): Boolean = try {
        for (file in files) {
            operations.delete(file)
            operations.flush(directory)
        }
        true
    } catch (_: IOException) {
        false
    }

    /** The new version is in place already, so a failure here does not mean that the save failed. */
    private fun flush() {
        try {
            operations.flush(directory)
        } catch (_: IOException) {
            // The system writes the names later by itself. An interruption until then leaves the version before.
        }
    }

    private companion object {
        const val NO_SPACE = "No space left on device"
    }
}

private fun File.readOrNull(): ByteArray? = try {
    readBytes()
} catch (_: IOException) {
    null
}
