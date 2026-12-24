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
import java.io.ByteArrayOutputStream
import java.util.UUID

const val PASSPHRASE = "correct horse bättery staple"
const val SIMPLE_URI = "otpauth://totp/Example:alice?secret=JBSWY3DPEHPK3PXP&issuer=Example"
const val SPECIAL_URI =
    "otpauth://totp/B%C3%BCcher%20%26%20%3CCo%3E:b%C3%B6b%40example.org?secret=JBSWY3DPEHPK3PXP" +
        "&issuer=B%C3%BCcher%20%26%20%3CCo%3E&algorithm=SHA512&digits=8&period=60"
private const val MEMORY = 64UL * 1024UL * 1024UL

fun encode(database: KeePassDatabase): ByteArray = ByteArrayOutputStream().also { database.encode(it) }.toByteArray()

fun decode(file: ByteArray, credentials: Credentials = passphraseCredentials()): KeePassDatabase =
    KeePassDatabase.decode(file.inputStream(), credentials)

fun passphraseCredentials() = Credentials.from(EncryptedValue.fromString(PASSPHRASE))

/** An empty database in the format of the app: KDBX 4.1 with Argon2id. */
fun emptyDatabase(): KeePassDatabase {
    val created = KeePassDatabase.Ver4x.create("NextAuth", Meta(generator = "NextAuth"), passphraseCredentials())
    val argon2id = (created.header.kdfParameters as KdfParameters.Argon2)
        .copy(variant = KdfParameters.Argon2.Variant.Argon2id, memory = MEMORY, iterations = 2U)
    return created.copy(header = created.header.copy(kdfParameters = argon2id))
}

/** An [emptyDatabase] with an entry at the top level and one in a folder. */
fun testDatabase(): KeePassDatabase = emptyDatabase().modifyParentGroup {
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
