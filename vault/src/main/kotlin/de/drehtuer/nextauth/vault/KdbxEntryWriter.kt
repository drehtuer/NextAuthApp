package de.drehtuer.nextauth.vault

import app.keemobile.kotpass.constants.BasicField
import app.keemobile.kotpass.cryptography.EncryptedValue
import app.keemobile.kotpass.models.Entry
import app.keemobile.kotpass.models.EntryFields
import app.keemobile.kotpass.models.EntryValue
import app.keemobile.kotpass.models.TimeData
import de.drehtuer.nextauth.domain.otp.OtpAccount
import de.drehtuer.nextauth.domain.otp.OtpAuthUri
import de.drehtuer.nextauth.domain.vault.EntryContent
import de.drehtuer.nextauth.domain.vault.VaultEntry
import kotlin.time.Instant
import kotlin.time.toJavaInstant

/** Translates [entry] and its history. Only what differs from the opaque data is changed. */
internal fun writeEntry(entry: VaultEntry): Entry {
    val current = writeContent(entry, entry.content)
    return current.copy(
        times = current.times.with(entry.created, entry.content.modified, entry.moved),
        previousParentGroup = entry.previousFolder,
        history = entry.history.map { writeContent(entry, it) },
    )
}

private fun writeContent(entry: VaultEntry, content: EntryContent): Entry {
    val base = (content.opaque as? EntryData)?.entry ?: Entry(entry.id, times = null)
    val isFavourite = FAVOURITE_TAG in base.tags
    return base.copy(
        uuid = entry.id,
        // The opaque data can be that of an earlier version, if the entry was edited since it was read.
        times = base.times?.copy(lastModificationTime = content.modified.toJavaInstant())
            ?: null.with(entry.created, content.modified, entry.moved),
        fields = base.fields
            .with(BasicField.Title(), content.provider)
            .with(BasicField.UserName(), content.account)
            .with(BasicField.Url(), content.link)
            .with(BasicField.Notes(), content.note)
            .withParameters(base, content),
        tags = when {
            content.favourite == isFavourite -> base.tags
            isFavourite -> base.tags - FAVOURITE_TAG
            else -> base.tags + FAVOURITE_TAG
        },
    )
}

/** Keeps the protection of the field, and a field that is missing and empty. */
private fun EntryFields.with(name: String, text: String): EntryFields {
    val value = this[name] ?: EntryValue.Plain("")
    return if (value.content == text) this else this + (name to value.map { text })
}

/** Keeps the URI as it is while it has the same parameters, because it can contain more than the app knows. */
private fun EntryFields.withParameters(base: Entry, content: EntryContent): EntryFields {
    val parameters = content.parameters
    if (parameters == null || parameters == base.otpParameters()) return this
    val uri = OtpAuthUri.write(OtpAccount(content.provider, content.account, parameters))
    return this + (OTP_FIELD to EntryValue.Encrypted(EncryptedValue.fromString(uri)))
}

internal fun TimeData?.with(created: Instant, modified: Instant, moved: Instant): TimeData =
    (this ?: TimeData.create(modified.toJavaInstant())).copy(
        creationTime = created.toJavaInstant(),
        lastModificationTime = modified.toJavaInstant(),
        locationChanged = moved.toJavaInstant(),
    )
