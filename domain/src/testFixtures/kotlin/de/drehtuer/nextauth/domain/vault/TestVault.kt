package de.drehtuer.nextauth.domain.vault

import de.drehtuer.nextauth.domain.otp.OtpAlgorithm
import de.drehtuer.nextauth.domain.otp.OtpKey
import de.drehtuer.nextauth.domain.otp.OtpParameters
import java.util.UUID
import kotlin.time.Instant

val TEST_TIME: Instant = Instant.fromEpochSeconds(1_800_000_000)

fun testFolder(name: String, parent: UUID?, id: UUID = UUID.randomUUID()) =
    VaultFolder(id, parent, name, created = TEST_TIME, modified = TEST_TIME, moved = TEST_TIME)

fun testContent(provider: String, account: String = "alice") = EntryContent(
    provider = provider,
    account = account,
    parameters = OtpParameters(OtpKey("a made-up key".encodeToByteArray())),
    modified = TEST_TIME,
)

fun testEntry(provider: String, folder: UUID, id: UUID = UUID.randomUUID()) =
    VaultEntry(id, folder, testContent(provider), created = TEST_TIME, moved = TEST_TIME)

/** A vault that uses everything the model can express, with different values wherever two could be mixed up. */
fun testVault(): Vault {
    val top = testFolder("NextAuth", parent = null)
    val work = testFolder("Work", top.id).copy(
        created = Instant.fromEpochSeconds(1_700_000_001),
        modified = Instant.fromEpochSeconds(1_700_000_002),
        moved = Instant.fromEpochSeconds(1_700_000_003),
    )
    val bin = testFolder("Recycle Bin", top.id)
    val mail = testFolder("Mail", work.id).copy(previousFolder = top.id)
    val rich = VaultEntry(
        id = UUID.randomUUID(),
        folder = mail.id,
        content = EntryContent(
            provider = "Bücher & <Co>",
            account = "alice@example.org",
            link = "https://example.org/?a=1&b=2",
            note = "Note\nwith two lines",
            parameters = OtpParameters(OtpKey(byteArrayOf(0, -1, 7)), OtpAlgorithm.SHA512, digits = 8, period = 60),
            favourite = true,
            modified = Instant.fromEpochSeconds(1_700_000_010),
        ),
        created = Instant.fromEpochSeconds(1_700_000_011),
        moved = Instant.fromEpochSeconds(1_700_000_012),
        previousFolder = work.id,
        history = listOf(
            testContent("Oldest").copy(modified = Instant.fromEpochSeconds(1_700_000_004)),
            testContent("Older").copy(modified = Instant.fromEpochSeconds(1_700_000_005), parameters = null),
        ),
    )
    val withoutCode = testEntry("Example without a code", top.id)
    return Vault(
        folders = listOf(top, work, mail, bin),
        entries = listOf(
            testEntry("Example", top.id),
            withoutCode.copy(content = withoutCode.content.copy(parameters = null)),
            rich,
            testEntry("Recycled", bin.id),
        ),
        recycleBin = RecycleBin(bin.id, Instant.fromEpochSeconds(1_700_000_020)),
        deletions = listOf(Deletion(UUID.randomUUID(), Instant.fromEpochSeconds(1_700_000_030))),
    )
}

/** This vault without what the codec adds for itself. */
fun Vault.withoutOpaqueData() = copy(
    folders = folders.map { it.copy(opaque = null) },
    entries = entries.map { entry ->
        entry.copy(
            content = entry.content.copy(opaque = null),
            history = entry.history.map { it.copy(opaque = null) },
        )
    },
    opaque = null,
)
