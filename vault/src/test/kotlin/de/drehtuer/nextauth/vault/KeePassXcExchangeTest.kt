package de.drehtuer.nextauth.vault

import app.keemobile.kotpass.database.header.DatabaseHeader
import app.keemobile.kotpass.database.header.KdfParameters
import de.drehtuer.nextauth.domain.otp.OtpAccount
import de.drehtuer.nextauth.domain.otp.OtpKey
import de.drehtuer.nextauth.domain.otp.OtpParameters
import de.drehtuer.nextauth.domain.vault.DecodeResult
import de.drehtuer.nextauth.domain.vault.FakeVaultFiles
import de.drehtuer.nextauth.domain.vault.NewEntry
import de.drehtuer.nextauth.domain.vault.PassphraseHash
import de.drehtuer.nextauth.domain.vault.StoreResult
import de.drehtuer.nextauth.domain.vault.Vault
import de.drehtuer.nextauth.domain.vault.VaultStore
import de.drehtuer.nextauth.domain.vault.recycledEntries
import de.drehtuer.nextauth.domain.vault.testVault
import de.drehtuer.nextauth.domain.vault.withEntry
import de.drehtuer.nextauth.domain.vault.withRecycledEntry
import java.io.File
import java.util.UUID
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.time.Instant
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Tag
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir

/** Whether kotpass and KeePassXC read each other's files (design.md, D3). */
@Tag("keepassxc")
class KeePassXcExchangeTest {
    @TempDir
    lateinit var directory: File

    private lateinit var file: File
    private lateinit var keePassXc: KeePassXc

    @BeforeEach
    fun `choose a file`() {
        file = directory.resolve("auth.kdbx")
        keePassXc = KeePassXc(file, PASSPHRASE)
    }

    @Test
    fun `KeePassXC reads a file from kotpass`() {
        file.writeBytes(encode(testDatabase()))

        assertEquals(setOf("Example", "Work/", "Work/Mail/", "Work/Mail/Bücher & <Co>"), keePassXc.paths())
        assertEquals("alice", keePassXc.field("Example", "UserName"))
        assertEquals("https://example.org/?a=1&b=2", keePassXc.field("Example", "URL"))
        assertEquals("First line\nsecond line", keePassXc.field("Example", "Notes"))
        assertEquals(SIMPLE_URI, keePassXc.field("Example", "otp"))
        assertEquals("böb@example.org", keePassXc.field("Work/Mail/Bücher & <Co>", "UserName"))
        assertEquals(SPECIAL_URI, keePassXc.field("Work/Mail/Bücher & <Co>", "otp"))
    }

    @Test
    fun `KeePassXC generates the same codes for a file from kotpass`() {
        file.writeBytes(encode(testDatabase()))

        assertSameCode("Example") { referenceCode(it) }
        assertSameCode("Work/Mail/Bücher & <Co>") { referenceCode(it, "SHA512", digits = 8, period = 60) }
    }

    @Test
    fun `kotpass reads a file from KeePassXC`() {
        keePassXc.importResource("/keepassxc.xml", directory)

        val database = decode(file.readBytes())
        val header = assertIs<DatabaseHeader.Ver4x>(database.header)
        val argon2 = assertIs<KdfParameters.Argon2>(header.kdfParameters)
        assertEquals(KdfParameters.Argon2.Variant.Argon2id, argon2.variant)

        val root = database.content.group
        assertEquals(listOf("Example"), root.entries.map { it.fields.title?.content })
        val work = root.groups.single { it.name == "Work" }
        val mail = work.groups.single()
        assertEquals("Mail", mail.name)

        val example = root.entries.single().fields
        assertEquals("alice", example.userName?.content)
        assertEquals("https://example.org/?a=1&b=2", example.url?.content)
        assertEquals("First line\nsecond line", example.notes?.content)
        assertEquals(SIMPLE_URI, example["otp"]?.content)

        val special = mail.entries.single().fields
        assertEquals("Bücher & <Co>", special.title?.content)
        assertEquals("böb@example.org", special.userName?.content)
        assertEquals(SPECIAL_URI, special["otp"]?.content)
    }

    @Test
    fun `KeePassXC generates the same codes after kotpass saved its file`() {
        keePassXc.importResource("/keepassxc.xml", directory)

        file.writeBytes(encode(decode(file.readBytes())))

        assertSameCode("Example") { referenceCode(it) }
        assertSameCode("Work/Mail/Bücher & <Co>") { referenceCode(it, "SHA512", digits = 8, period = 60) }
    }

    @Test
    fun `KeePassXC reads a vault from the app and generates the same codes`() {
        val vault = testVault()
        file.writeBytes(KdbxVaultCodec().encode(vault, PassphraseHash.of(PASSPHRASE)))

        assertEquals(
            setOf("Example", "Example without a code", "Recycle Bin/", "Recycle Bin/Recycled") +
                setOf("Work/", "Work/Mail/", "Work/Mail/Bücher & <Co>"),
            keePassXc.paths(),
        )
        val path = "Work/Mail/Bücher & <Co>"
        val content = vault.entries.single { it.content.favourite }.content
        assertEquals(content.account, keePassXc.field(path, "UserName"))
        assertEquals(content.link, keePassXc.field(path, "URL"))
        assertEquals(content.note, keePassXc.field(path, "Notes"))
        assertEquals("Favorite", keePassXc.field(path, "Tags"))
        assertSameCode(path) { checkNotNull(content.parameters).codeAt(Instant.fromEpochSeconds(it)) }
    }

    /** `:app` writes these bytes to the place that the user has chosen. */
    @Test
    fun `KeePassXC opens an exported copy`() = runTest {
        val store = VaultStore(KdbxVaultCodec(), FakeVaultFiles(), Dispatchers.IO)
        assertEquals(StoreResult.STORED, store.save(testVault(), PassphraseHash.of(PASSPHRASE)))
        file.writeBytes(checkNotNull(store.file()))
        assertContains(keePassXc.paths(), "Work/Mail/Bücher & <Co>")
    }

    @Test
    fun `the app reads a vault from KeePassXC and generates the same codes`() {
        keePassXc.importResource("/keepassxc.xml", directory)

        val opened = KdbxVaultCodec().decode(file.readBytes(), PassphraseHash.of(PASSPHRASE))
        val vault = assertIs<DecodeResult.Opened>(opened).vault

        assertEquals(setOf("NextAuth", "Work", "Mail"), vault.folders.map { it.name }.toSet())
        for ((provider, path) in listOf("Example" to "Example", "Bücher & <Co>" to "Work/Mail/Bücher & <Co>")) {
            val parameters = vault.entries.single { it.content.provider == provider }.content.parameters
            assertSameCode(path) { checkNotNull(parameters).codeAt(Instant.fromEpochSeconds(it)) }
        }
    }

    @Test
    fun `KeePassXC uses the recycle bin of the app`() {
        val now = Instant.fromEpochSeconds(System.currentTimeMillis() / MILLIS)
        val top = Vault.empty(UUID.randomUUID(), now)
        val added = listOf("Deleted by the app", "Deleted by KeePassXC").fold(top) { vault, name ->
            val account = OtpAccount(name, "alice", OtpParameters(OtpKey(name.encodeToByteArray())))
            vault.withEntry(NewEntry(account), UUID.randomUUID(), vault.topLevel.id, now)
        }
        val deleted = added.withRecycledEntry(added.entries.first().id, UUID.randomUUID(), now)
        file.writeBytes(KdbxVaultCodec().encode(deleted, PassphraseHash.of(PASSPHRASE)))
        assertEquals(setOf("Deleted by KeePassXC", "Recycle Bin/", "Recycle Bin/Deleted by the app"), keePassXc.paths())

        keePassXc.run("rm", "-q", file.path, "Deleted by KeePassXC")
        val opened = KdbxVaultCodec().decode(file.readBytes(), PassphraseHash.of(PASSPHRASE))
        val vault = assertIs<DecodeResult.Opened>(opened).vault
        assertEquals(added.entries.map { it.id }.toSet(), vault.recycledEntries().map { it.id }.toSet())
        assertEquals(deleted.recycleBin?.folder, vault.recycleBin?.folder)
    }

    /** Compares with the codes before and after the call, because a period can end during it. */
    private fun assertSameCode(path: String, reference: (Long) -> String) {
        val before = reference(System.currentTimeMillis() / MILLIS)
        val code = keePassXc.code(path)
        assertContains(setOf(before, reference(System.currentTimeMillis() / MILLIS)), code)
    }

    private companion object {
        const val MILLIS = 1000L
    }
}
