package de.drehtuer.nextauth.domain.otp

/**
 * What an `otpauth` URI contains: the [parameters] of the codes, the [provider] and the [name] of the account there.
 * Provider and name can be empty. The text form contains neither.
 */
data class OtpAccount(val provider: String, val name: String, val parameters: OtpParameters) {
    override fun toString(): String = "OtpAccount(hidden)"
}
