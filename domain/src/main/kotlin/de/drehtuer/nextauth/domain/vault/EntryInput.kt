package de.drehtuer.nextauth.domain.vault

import de.drehtuer.nextauth.domain.otp.Base32
import de.drehtuer.nextauth.domain.otp.OtpAccount
import de.drehtuer.nextauth.domain.otp.OtpAlgorithm
import de.drehtuer.nextauth.domain.otp.OtpKey
import de.drehtuer.nextauth.domain.otp.OtpParameters

/** What is wrong with the input for an entry. */
enum class EntryProblem {
    /** Neither the provider nor the account was entered. */
    NO_NAME,
    INVALID_KEY,

    /** Only web addresses are accepted. */
    INVALID_LINK,
    INVALID_PERIOD,
}

/** An entry as the user has typed it. The text form contains nothing of it. */
data class EntryInput(
    val provider: String,
    val account: String,
    val key: String,
    val link: String = "",
    val algorithm: OtpAlgorithm = OtpAlgorithm.SHA1,
    val digits: Int = OtpParameters.DEFAULT_DIGITS,
    val period: String = OtpParameters.DEFAULT_PERIOD.toString(),
) {
    val problems: Set<EntryProblem>
        get() = buildSet {
            if (provider.isBlank() && account.isBlank()) add(EntryProblem.NO_NAME)
            if (Base32.decode(key) == null) add(EntryProblem.INVALID_KEY)
            if (link.isNotBlank() && !isWebAddress(link.trim())) add(EntryProblem.INVALID_LINK)
            if (readPeriod() == null) add(EntryProblem.INVALID_PERIOD)
        }

    /** The entry without its folder, or null if there are [problems]. */
    fun read(): NewEntry? {
        val bytes = Base32.decode(key)
        val period = readPeriod()
        if (problems.isNotEmpty() || bytes == null || period == null) return null
        val parameters = OtpParameters(OtpKey(bytes), algorithm, digits, period)
        return NewEntry(OtpAccount(provider.trim(), account.trim(), parameters), link.trim())
    }

    private fun readPeriod() = period.trim().toIntOrNull()?.takeIf { it in OtpParameters.SUPPORTED_PERIODS }

    override fun toString(): String = "EntryInput(hidden)"
}

/** Whether [text] is an address that the browser can open. Others could start something else on the phone. */
fun isWebAddress(text: String): Boolean = WEB_ADDRESS.matches(text)

private val WEB_ADDRESS = Regex("https?://[^\\s/?#]+\\S*", RegexOption.IGNORE_CASE)
