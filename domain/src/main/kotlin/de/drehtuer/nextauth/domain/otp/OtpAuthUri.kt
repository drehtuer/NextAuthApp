package de.drehtuer.nextauth.domain.otp

/** The result of reading an `otpauth` URI. */
sealed interface OtpAuthResult {
    data class Read(val account: OtpAccount) : OtpAuthResult

    data class Rejected(val problem: OtpAuthProblem) : OtpAuthResult
}

/** Why the app cannot generate codes from a text. */
enum class OtpAuthProblem {
    NOT_OTPAUTH,
    COUNTER_BASED,
    UNKNOWN_TYPE,
    INVALID_KEY,
    UNSUPPORTED_ALGORITHM,
    UNSUPPORTED_DIGITS,
    UNSUPPORTED_PERIOD,
    UNSUPPORTED_ENCODER,
}

/**
 * Reads and writes `otpauth://totp/` URIs, which QR codes and the `otp` field of KeePass entries contain. See
 * https://github.com/google/google-authenticator/wiki/Key-Uri-Format.
 */
object OtpAuthUri {
    private const val SCHEME = "otpauth://"
    private const val TOTP = "totp"
    private const val HOTP = "hotp"
    private const val HEX = 16
    private const val UNRESERVED = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789-._~"
    private val ESCAPED = Regex("(%[0-9A-Fa-f]{2})+")

    /** Reads [uri]. Spaces around the provider and the account are removed. */
    fun read(uri: String): OtpAuthResult {
        val text = uri.trim()
        if (!text.startsWith(SCHEME, ignoreCase = true)) return OtpAuthResult.Rejected(OtpAuthProblem.NOT_OTPAUTH)

        val content = text.drop(SCHEME.length).substringBefore('#')
        val path = content.substringBefore('?')
        return when (path.substringBefore('/').lowercase()) {
            TOTP -> readTotp(unescape(path.substringAfter('/', "")), readQuery(content.substringAfter('?', "")))
            HOTP -> OtpAuthResult.Rejected(OtpAuthProblem.COUNTER_BASED)
            else -> OtpAuthResult.Rejected(OtpAuthProblem.UNKNOWN_TYPE)
        }
    }

    /** Writes [account] with all parameters, also those with the default value. */
    fun write(account: OtpAccount): String {
        val name = escape(account.name)
        val label = when {
            account.provider.isNotEmpty() -> "${escape(account.provider)}:$name"
            // Without the first colon, the part before the other one would be read as the provider.
            ':' in account.name -> ":$name"
            else -> name
        }
        val query = listOfNotNull(
            "secret=${Base32.encode(account.parameters.key.toByteArray())}",
            "issuer=${escape(account.provider)}".takeIf { account.provider.isNotEmpty() },
            "algorithm=${account.parameters.algorithm}",
            "digits=${account.parameters.digits}",
            "period=${account.parameters.period}",
        )
        return "$SCHEME$TOTP/$label?${query.joinToString("&")}"
    }

    private fun readTotp(label: String, query: Map<String, String>): OtpAuthResult {
        val key = Base32.decode(query["secret"].orEmpty())
        val algorithm = readAlgorithm(query["algorithm"])
        val digits = readNumber(query["digits"], OtpParameters.DEFAULT_DIGITS, OtpParameters.SUPPORTED_DIGITS)
        val period = readNumber(query["period"], OtpParameters.DEFAULT_PERIOD, OtpParameters.SUPPORTED_PERIODS)
        return when {
            key == null -> OtpAuthResult.Rejected(OtpAuthProblem.INVALID_KEY)
            "encoder" in query -> OtpAuthResult.Rejected(OtpAuthProblem.UNSUPPORTED_ENCODER)
            algorithm == null -> OtpAuthResult.Rejected(OtpAuthProblem.UNSUPPORTED_ALGORITHM)
            digits == null -> OtpAuthResult.Rejected(OtpAuthProblem.UNSUPPORTED_DIGITS)
            period == null -> OtpAuthResult.Rejected(OtpAuthProblem.UNSUPPORTED_PERIOD)
            else -> {
                val (provider, name) = readLabel(label, query["issuer"].orEmpty())
                val parameters = OtpParameters(OtpKey(key), algorithm, digits, period)
                OtpAuthResult.Read(OtpAccount(provider.trim(), name.trim(), parameters))
            }
        }
    }

    /** The provider and the account. The label is `account` or `provider:account`. */
    internal fun readLabel(label: String, issuer: String): Pair<String, String> = when {
        issuer.isEmpty() -> label.substringBefore(':', "") to label.substringAfter(':')
        // The issuer can contain a colon itself.
        label.startsWith("$issuer:") -> issuer to label.drop(issuer.length + 1)
        else -> issuer to label.substringAfter(':')
    }

    private fun readAlgorithm(text: String?): OtpAlgorithm? = if (text ==
        null
    ) {
        OtpAlgorithm.SHA1
    } else {
        OtpAlgorithm.entries.find { it.name == text.uppercase().replace("-", "") }
    }

    private fun readNumber(text: String?, default: Int, supported: IntRange): Int? =
        if (text == null) default else text.toIntOrNull()?.takeIf { it in supported }

    /** The parameters by their name in lower case, without empty ones. The first of the same name counts. */
    private fun readQuery(query: String): Map<String, String> = query.split('&').reversed()
        .associate { it.substringBefore('=').lowercase() to unescape(it.substringAfter('=', "").replace('+', ' ')) }
        .filterValues { it.isNotEmpty() }

    /** Characters that are not escaped correctly are taken literally. */
    private fun unescape(text: String): String = ESCAPED.replace(text) { match ->
        match.value.split('%').drop(1).map { it.toInt(HEX).toByte() }.toByteArray().decodeToString()
    }

    private fun escape(text: String): String = text.encodeToByteArray().joinToString("") { byte ->
        val character = byte.toInt().toChar()
        if (character in UNRESERVED) character.toString() else "%${byte.toHexString(HexFormat.UpperCase)}"
    }
}
