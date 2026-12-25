package de.drehtuer.nextauth.domain.vault

/** Keeps the files in memory. While [failure] is set, storing fails with it. */
class FakeVaultFiles(var vault: ByteArray? = null, var previous: ByteArray? = null) : VaultFiles {
    var failure: StoreResult? = null

    override fun exists() = vault != null || previous != null

    override fun read() = vault

    override fun readPrevious() = previous

    override fun replace(file: ByteArray) = store {
        previous = vault ?: previous
        vault = file
    }

    override fun restorePrevious() = store { vault = previous }

    override fun replaceAll(file: ByteArray) = store {
        previous = null
        vault = file
    }

    override fun delete(): Boolean {
        previous = null
        vault = null
        return true
    }

    private fun store(write: () -> Unit) = failure ?: StoreResult.STORED.also { write() }
}
