package de.drehtuer.nextauth.vault

import app.keemobile.kotpass.database.header.DatabaseHeader
import app.keemobile.kotpass.database.header.KdfParameters
import java.io.File
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertIs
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
