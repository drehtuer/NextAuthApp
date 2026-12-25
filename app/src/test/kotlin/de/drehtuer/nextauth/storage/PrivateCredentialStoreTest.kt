package de.drehtuer.nextauth.storage

import de.drehtuer.nextauth.domain.crypto.Ciphertext
import de.drehtuer.nextauth.domain.crypto.SecretBytes
import de.drehtuer.nextauth.domain.crypto.decrypt
import de.drehtuer.nextauth.domain.crypto.encrypt
import de.drehtuer.nextauth.domain.crypto.randomSecret
import de.drehtuer.nextauth.domain.nextcloud.AccountName
import de.drehtuer.nextauth.domain.nextcloud.NextcloudAccount
import de.drehtuer.nextauth.keystore.SecretCipher
import java.io.File
import java.io.IOException
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class PrivateCredentialStoreTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val file get() = folder.root.resolve("account")
    private val cipher = FakeSecretCipher()
    private val store get() = PrivateCredentialStore(folder.root, cipher)
    private val account = NextcloudAccount("https://cloud.example.org", "älice@example.org", "app-password")
    private val name = AccountName(account.serverUrl, account.loginName)

    @Test
    fun `a saved account is the same after a restart`() {
        assertNull(store.load())
        assertNull(store.name())
        assertTrue(store.save(account))
        assertEquals(account, store.load())
        assertEquals(name, store.name())
        assertEquals(listOf("account"), folder.root.list()?.toList())
    }

    @Test
    fun `the app password is not readable in the file`() {
        store.save(account)
        assertFalse(account.appPassword in file.readBytes().decodeToString())
    }

    @Test
    fun `without the key, only the name of the account is known`() {
        store.save(account)
        cipher.key = randomSecret()
        assertNull(store.load())
        assertEquals(name, store.name())
    }

    @Test
    fun `nothing is saved if the password cannot be encrypted`() {
        store.save(account)
        cipher.isAvailable = false
        assertFalse(store.save(account.copy(appPassword = "another")))
        cipher.isAvailable = true
        assertEquals(account, store.load())
    }

    @Test
    fun `the key is deleted with the account`() {
        store.save(account)
        assertTrue(store.delete())
        assertTrue(cipher.isDeleted)
        assertNull(store.name())
        assertEquals(emptyList(), folder.root.list()?.toList())
    }

    @Test
    fun `the key stays if the account cannot be deleted`() {
        store.save(account)
        val failing = object : FileOperations by StorageOperations {
            override fun delete(file: File) = throw IOException()
        }
        assertFalse(PrivateCredentialStore(folder.root, cipher, failing).delete())
        assertFalse(cipher.isDeleted)
        assertEquals(account, store.load())
    }

    @Test
    fun `incomplete data is not read`() {
        store.save(account)
        val bytes = file.readBytes()
        for (size in bytes.indices) {
            file.writeBytes(bytes.copyOf(size))
            assertNull(store.load(), "$size bytes")
            assertNull(store.name(), "$size bytes")
        }
    }
}

/** Encrypts with a [key] in memory. */
class FakeSecretCipher : SecretCipher {
    var key = randomSecret()
    var isAvailable = true
    var isDeleted = false

    override fun encrypt(secret: SecretBytes): Ciphertext? = if (isAvailable) encrypt(secret, key) else null

    override fun decrypt(encrypted: Ciphertext): SecretBytes? = decrypt(encrypted, key)

    override fun delete() {
        isDeleted = true
    }
}
