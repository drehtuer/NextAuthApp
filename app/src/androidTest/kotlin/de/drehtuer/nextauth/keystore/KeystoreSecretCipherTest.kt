package de.drehtuer.nextauth.keystore

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import de.drehtuer.nextauth.domain.crypto.Ciphertext
import de.drehtuer.nextauth.domain.crypto.SecretBytes
import de.drehtuer.nextauth.domain.nextcloud.NextcloudAccount
import de.drehtuer.nextauth.storage.PrivateCredentialStore
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith

/** The encryption of the app password with the real Android Keystore, in a folder of its own. */
@RunWith(AndroidJUnit4::class)
class KeystoreSecretCipherTest {
    private val cipher = KeystoreSecretCipher("test-credentials")
    private val directory =
        InstrumentationRegistry.getInstrumentation().targetContext.cacheDir.resolve("test-credentials")
    private val secret = SecretBytes("app-password".encodeToByteArray())

    @After
    fun deleteAll() {
        cipher.delete()
        directory.deleteRecursively()
    }

    @Test
    fun theAppPasswordIsNotReadableInTheFiles() {
        directory.mkdirs()
        val account = NextcloudAccount("https://cloud.example.org", "alice", "app-password")
        val store = PrivateCredentialStore(directory, cipher)
        assertTrue(store.save(account))
        assertEquals(account, PrivateCredentialStore(directory, KeystoreSecretCipher("test-credentials")).load())

        val files = directory.walk().filter { it.isFile }.toList()
        assertEquals(1, files.size)
        for (file in files) assertFalse(account.appPassword in file.readBytes().toString(Charsets.ISO_8859_1))

        cipher.delete()
        assertNull(store.load())
    }

    @Test
    fun everyEncryptionIsDifferent() {
        val first = assertNotNull(cipher.encrypt(secret))
        assertNotEquals(first, cipher.encrypt(secret))
        assertEquals(secret, cipher.decrypt(first))
    }

    @Test
    fun damagedDataIsNotRead() {
        val bytes = assertNotNull(cipher.encrypt(secret)).toByteArray()
        assertNull(cipher.decrypt(Ciphertext(bytes.copyOf(5))))
        assertNull(cipher.decrypt(Ciphertext(bytes.also { it[it.lastIndex] = (it.last() + 1).toByte() })))
    }
}
