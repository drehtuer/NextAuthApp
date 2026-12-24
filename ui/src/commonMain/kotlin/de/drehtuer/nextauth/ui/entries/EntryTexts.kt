package de.drehtuer.nextauth.ui.entries

import de.drehtuer.nextauth.domain.otp.OtpAlgorithm
import de.drehtuer.nextauth.domain.otp.OtpParameters
import de.drehtuer.nextauth.domain.vault.ChangeResult
import de.drehtuer.nextauth.domain.vault.EntryContent
import de.drehtuer.nextauth.domain.vault.EntryProblem

internal val EntryProblem.text: String
    get() = when (this) {
        EntryProblem.NO_NAME -> "Enter the provider or the account"
        EntryProblem.INVALID_KEY -> "The key is not valid. It has the letters A to Z and the digits 2 to 7"
        EntryProblem.INVALID_LINK -> "The link has to begin with https:// or http://"
        EntryProblem.INVALID_PERIOD ->
            OtpParameters.SUPPORTED_PERIODS.run { "The time has to be from $first to $last seconds" }
    }

/** Why a change of the vault was not saved. */
internal val ChangeResult.failureText: String
    get() = when (this) {
        ChangeResult.STORAGE_FULL -> "Not saved, because the storage is full. Nothing has changed"
        else -> "Not saved. Nothing has changed"
    }

internal val OtpAlgorithm.text: String
    get() = when (this) {
        OtpAlgorithm.SHA1 -> "SHA-1"
        OtpAlgorithm.SHA256 -> "SHA-256"
        OtpAlgorithm.SHA512 -> "SHA-512"
    }

/** The provider and the account in one line. */
internal val EntryContent.name: String
    get() = listOf(provider, account).filter { it.isNotEmpty() }.joinToString(", ")
