package de.drehtuer.nextauth.vault

import app.keemobile.kotpass.cryptography.EncryptedValue
import app.keemobile.kotpass.database.modifiers.modifyParentGroup
import app.keemobile.kotpass.models.Entry
import app.keemobile.kotpass.models.EntryFields
import app.keemobile.kotpass.models.EntryValue
import de.drehtuer.nextauth.domain.vault.DecodeResult
import de.drehtuer.nextauth.domain.vault.EntryContent
import de.drehtuer.nextauth.domain.vault.PassphraseHash
import de.drehtuer.nextauth.domain.vault.Vault
import de.drehtuer.nextauth.domain.vault.testEntry
import java.util.UUID
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource

/** Entries that the app shows without a code keep everything they contain. */
class EntriesWithoutCodeTest {
    private val codec = KdbxVaultCodec()
    private val hash = PassphraseHash.of(PASSPHRASE)

    @Test
    fun `an entry with only a user name and a password survives a save`() = assertKept(entry())

    @ParameterizedTest
    @ValueSource(
        strings = [
            "otpauth://hotp/Example:alice?secret=JBSWY3DPEHPK3PXP&counter=5",
            "otpauth://totp/Steam:alice?secret=JBSWY3DPEHPK3PXP&period=30&digits=5&issuer=Steam&encoder=steam",
            "otpauth://totp/Example:alice?secret=JBSWY3DPEHPK3PXP&algorithm=MD5",
            "otpauth://totp/Example:alice?secret=not-base32",
            "key=JBSWY3DPEHPK3PXP&step=30&size=6",
            "something else",
        ],
    )
    fun `an entry with an unsupported code survives a save`(otp: String) = assertKept(entry("otp" to otp))

    @Test
    fun `codes that other apps store in fields of their own survive a save`() = assertKept(
        entry(
            "TOTP Seed" to "JBSWY3DPEHPK3PXP",
            "TOTP Settings" to "30;6",
            "HmacOtp-Secret-Base32" to "JBSWY3DPEHPK3PXP",
        ),
    )

    /** Saves [entry] after a change to another one, and after changes to itself. */
    private fun assertKept(entry: Entry) {
        val fields = entry.texts()
        val opened = open(encode(emptyDatabase().modifyParentGroup { copy(entries = listOf(entry)) }))
        assertNull(opened.entries.single().content.parameters)

        val withOther = opened.copy(entries = opened.entries + testEntry("Other", opened.topLevel.id))
        assertEquals(fields, savedEntry(withOther).texts())
        assertEquals(listOf(fields), savedEntry(withOther).history.map { it.texts() })

        val renamed = opened.withContent { it.copy(provider = "New name", favourite = true) }
        assertEquals(fields + ("Title" to ("New name" to false)), savedEntry(renamed).texts())
    }

    private fun Vault.withContent(change: (EntryContent) -> EntryContent) =
        copy(entries = entries.map { it.copy(content = change(it.content)) })

    private fun open(file: ByteArray) = assertIs<DecodeResult.Opened>(codec.decode(file, hash)).vault

    /** The first entry after saving, opening and saving [vault] again. */
    private fun savedEntry(vault: Vault): Entry =
        decode(codec.encode(open(codec.encode(vault, hash)), hash)).content.group.entries.first()

    /** The value of each field, and whether it is protected. */
    private fun Entry.texts() = fields.map { (name, value) ->
        name to (value.content to (value is EntryValue.Encrypted))
    }
        .toMap()

    private fun entry(vararg secrets: Pair<String, String>): Entry {
        val plain = mapOf(
            "Title" to "Example",
            "UserName" to "alice",
            "URL" to "",
            "Notes" to "A note",
            "Extra" to "text",
        )
        val protected = mapOf("Password" to "a made-up password") + secrets
        val fields = plain.map { (name, text) -> name to EntryValue.Plain(text) } +
            protected.map { (name, text) -> name to EntryValue.Encrypted(EncryptedValue.fromString(text)) }
        val entry = Entry(UUID.randomUUID(), fields = EntryFields.of(*fields.toTypedArray()))
        return entry.copy(history = listOf(entry))
    }
}
