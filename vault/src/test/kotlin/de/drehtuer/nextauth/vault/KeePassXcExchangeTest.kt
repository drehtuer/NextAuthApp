package de.drehtuer.nextauth.vault

import app.keemobile.kotpass.cryptography.EncryptedValue
import app.keemobile.kotpass.database.Credentials
import app.keemobile.kotpass.database.KeePassDatabase
import app.keemobile.kotpass.database.decode
import app.keemobile.kotpass.database.encode
import app.keemobile.kotpass.database.header.KdfParameters
import app.keemobile.kotpass.database.modifiers.modifyParentGroup
import app.keemobile.kotpass.models.Entry
import app.keemobile.kotpass.models.EntryFields
import app.keemobile.kotpass.models.EntryValue
import app.keemobile.kotpass.models.Group
import app.keemobile.kotpass.models.Meta
import java.io.File
import java.util.UUID
import kotlin.test.assertContains
import kotlin.test.assertEquals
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
        write(database())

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
        write(database())

        assertSameCode("Example") { referenceCode(it) }
        assertSameCode("Work/Mail/Bücher & <Co>") { referenceCode(it, "SHA512", digits = 8, period = 60) }
    }

    @Test
    fun `kotpass reads a file from KeePassXC`() {
        importIntoKeePassXc()

        val root = read().content.group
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
        importIntoKeePassXc()

        write(read())

        assertSameCode("Example") { referenceCode(it) }
        assertSameCode("Work/Mail/Bücher & <Co>") { referenceCode(it, "SHA512", digits = 8, period = 60) }
    }

    private fun importIntoKeePassXc() {
        val xml = directory.resolve("keepassxc.xml")
        xml.writeBytes(checkNotNull(javaClass.getResourceAsStream("/keepassxc.xml")).readBytes())
        keePassXc.import(xml)
    }

    private fun read(): KeePassDatabase = file.inputStream().use { KeePassDatabase.decode(it, credentials()) }

    private fun write(database: KeePassDatabase) {
        file.outputStream().use { database.encode(it) }
    }

    /** Compares with the codes before and after the call, because a period can end during it. */
    private fun assertSameCode(path: String, reference: (Long) -> String) {
        val before = reference(System.currentTimeMillis() / MILLIS)
        val code = keePassXc.code(path)
        assertContains(setOf(before, reference(System.currentTimeMillis() / MILLIS)), code)
    }

    private fun database(): KeePassDatabase {
        val created = KeePassDatabase.Ver4x.create("NextAuth", Meta(generator = "NextAuth"), credentials())
        val argon2id = (created.header.kdfParameters as KdfParameters.Argon2)
            .copy(variant = KdfParameters.Argon2.Variant.Argon2id, memory = MEMORY, iterations = 2U)
        return created.copy(header = created.header.copy(kdfParameters = argon2id)).modifyParentGroup {
            copy(
                entries = listOf(
                    entry("Example", "alice", "https://example.org/?a=1&b=2", "First line\nsecond line", SIMPLE_URI),
                ),
                groups = listOf(
                    group(
                        "Work",
                        groups = listOf(
                            group(
                                "Mail",
                                entries = listOf(entry("Bücher & <Co>", "böb@example.org", "", "", SPECIAL_URI)),
                            ),
                        ),
                    ),
                ),
            )
        }
    }

    private fun group(name: String, groups: List<Group> = emptyList(), entries: List<Entry> = emptyList()) =
        Group(UUID.randomUUID(), name, groups = groups, entries = entries)

    private fun entry(title: String, userName: String, url: String, notes: String, otp: String) = Entry(
        UUID.randomUUID(),
        fields = EntryFields.of(
            "Title" to EntryValue.Plain(title),
            "UserName" to EntryValue.Plain(userName),
            "Password" to EntryValue.Encrypted(EncryptedValue.fromString("")),
            "URL" to EntryValue.Plain(url),
            "Notes" to EntryValue.Plain(notes),
            "otp" to EntryValue.Encrypted(EncryptedValue.fromString(otp)),
        ),
    )

    private fun credentials() = Credentials.from(EncryptedValue.fromString(PASSPHRASE))

    private companion object {
        const val PASSPHRASE = "correct horse bättery staple"
        const val MILLIS = 1000L
        const val MEMORY = 64UL * 1024UL * 1024UL
        const val SIMPLE_URI = "otpauth://totp/Example:alice?secret=JBSWY3DPEHPK3PXP&issuer=Example"
        const val SPECIAL_URI =
            "otpauth://totp/B%C3%BCcher%20%26%20%3CCo%3E:b%C3%B6b%40example.org?secret=JBSWY3DPEHPK3PXP" +
                "&issuer=B%C3%BCcher%20%26%20%3CCo%3E&algorithm=SHA512&digits=8&period=60"
    }
}
