package de.drehtuer.nextauth.vault

import app.keemobile.kotpass.database.Credentials
import app.keemobile.kotpass.database.KeePassDatabase
import app.keemobile.kotpass.database.encodeAsXml
import app.keemobile.kotpass.errors.CryptoError
import java.io.File
import java.security.MessageDigest
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import org.junit.jupiter.api.Tag
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.junit.jupiter.api.io.TempDir

/** Whether the SHA-256 of the passphrase, passed as key file content, replaces the passphrase (design.md, D4). */
class PassphraseHashTest {
    @TempDir
    lateinit var directory: File

    @Test
    fun `the hash opens a file that was saved with the passphrase`() {
        val file = encode(testDatabase())

        val withPassphrase = decode(file)
        val withHash = decode(file, Credentials.from(passphraseHash()))

        assertEquals(contentOf(withPassphrase), contentOf(withHash))
    }

    @Test
    fun `the passphrase opens a file that was saved with the hash`() {
        val opened = decode(encode(testDatabase()), Credentials.from(passphraseHash()))

        val saved = encode(opened)

        assertEquals(contentOf(opened), contentOf(decode(saved)))
    }

    @Test
    fun `another hash is rejected like a wrong passphrase`() {
        val file = encode(testDatabase())

        assertThrows<CryptoError.InvalidKey> { decode(file, Credentials.from(ByteArray(HASH_SIZE))) }
    }

    /** The caller has to pass a copy if it still needs the hash. If this fails, the copy is no longer necessary. */
    @Test
    fun `kotpass overwrites the array it is given`() {
        val hash = passphraseHash()

        Credentials.from(hash)

        assertFalse(passphraseHash().contentEquals(hash))
    }

    @Test
    @Tag("keepassxc")
    fun `the hash opens a file from KeePassXC, and KeePassXC the file that was saved with it`() {
        val file = directory.resolve("auth.kdbx")
        val keePassXc = KeePassXc(file, PASSPHRASE)
        keePassXc.importResource("/keepassxc.xml", directory)
        val before = keePassXc.paths()

        val opened = decode(file.readBytes(), Credentials.from(passphraseHash()))
        file.writeBytes(encode(opened))

        assertEquals(contentOf(decode(file.readBytes())), contentOf(opened))
        assertEquals(before, keePassXc.paths())
        assertEquals(SIMPLE_URI, keePassXc.field("Example", "otp"))
    }

    /** As XML, because protected values are compared with their random salt otherwise. */
    private fun contentOf(database: KeePassDatabase): String = database.encodeAsXml()

    private fun passphraseHash(): ByteArray =
        MessageDigest.getInstance("SHA-256").digest(PASSPHRASE.encodeToByteArray())

    private companion object {
        const val HASH_SIZE = 32
    }
}
