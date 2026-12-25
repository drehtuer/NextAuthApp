package de.drehtuer.nextauth.storage

import de.drehtuer.nextauth.domain.crypto.Ciphertext
import de.drehtuer.nextauth.domain.crypto.SecretBytes
import de.drehtuer.nextauth.domain.nextcloud.AccountName
import de.drehtuer.nextauth.domain.nextcloud.CredentialStore
import de.drehtuer.nextauth.domain.nextcloud.NextcloudAccount
import de.drehtuer.nextauth.keystore.SecretCipher
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File

/** The Nextcloud account in [directory], the app's private storage. The [cipher] encrypts the app password. */
class PrivateCredentialStore(
    directory: File,
    private val cipher: SecretCipher,
    operations: FileOperations = StorageOperations,
) : CredentialStore {
    private val value =
        StoredValue(directory, "account", operations, DataOutputStream::writeAccount, DataInputStream::readAccount)

    override fun name(): AccountName? = value.load()?.name

    override fun load(): NextcloudAccount? {
        val stored = value.load() ?: return null
        val password = cipher.decrypt(stored.password) ?: return null
        return NextcloudAccount(
            stored.name.serverUrl,
            stored.name.loginName,
            password.toByteArray().decodeToString(),
        )
    }

    override fun save(account: NextcloudAccount): Boolean {
        val password = cipher.encrypt(SecretBytes(account.appPassword.encodeToByteArray())) ?: return false
        return value.save(StoredAccount(AccountName(account.serverUrl, account.loginName), password))
    }

    override fun delete(): Boolean = value.delete().also { if (it) cipher.delete() }
}

private class StoredAccount(val name: AccountName, val password: Ciphertext)

private fun DataOutputStream.writeAccount(account: StoredAccount) {
    writeUTF(account.name.serverUrl)
    writeUTF(account.name.loginName)
    writeCiphertext(account.password)
}

private fun DataInputStream.readAccount() =
    StoredAccount(AccountName(readUTF(), readUTF()), readCiphertext() ?: throw damaged())
