package de.drehtuer.nextauth.domain.vault

/** Why a new passphrase is not accepted. */
enum class PassphraseProblem {
    TOO_SHORT,
    DIFFERENT,

    /** The vault had it before. Only the open vault can tell this. */
    USED_BEFORE,
}

const val MIN_PASSPHRASE_LENGTH = 12

/** The problem of a new [passphrase] that was entered twice, or null if it can be used. */
fun checkNewPassphrase(passphrase: String, repetition: String): PassphraseProblem? = when {
    passphrase.codePointCount(0, passphrase.length) < MIN_PASSPHRASE_LENGTH -> PassphraseProblem.TOO_SHORT
    passphrase != repetition -> PassphraseProblem.DIFFERENT
    else -> null
}
