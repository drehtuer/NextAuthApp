package de.drehtuer.nextauth.domain.nextcloud

import java.net.URI
import java.net.URISyntaxException

/** The outcome of checking the address of the Nextcloud server as the user enters it. */
sealed interface ServerAddress {
    /** The normalised address: `https://`, host in lower case, no slash at the end. */
    data class Valid(val url: String) : ServerAddress

    data class Invalid(val problem: LoginProblem) : ServerAddress

    companion object {
        private const val NO_PORT = -1
        private val PORTS = 1..65535

        /** Checks [input]. An address without a scheme gets `https://`, and every other scheme is refused. */
        fun parse(input: String): ServerAddress {
            val address = input.trim()
            val uri = toUri(if ("://" in address) address else "https://$address")
            return when {
                address.isEmpty() -> Invalid(LoginProblem.EMPTY_ADDRESS)
                uri == null -> Invalid(LoginProblem.MALFORMED_ADDRESS)
                !uri.scheme.equals("https", ignoreCase = true) -> Invalid(LoginProblem.NOT_HTTPS)
                !uri.isOnlyPlace() -> Invalid(LoginProblem.MALFORMED_ADDRESS)
                else -> Valid(normalised(uri))
            }
        }

        private fun toUri(address: String): URI? = try {
            URI(address)
        } catch (_: URISyntaxException) {
            null
        }

        private fun URI.isOnlyPlace() = host != null &&
            (port == NO_PORT || port in PORTS) &&
            listOf(rawUserInfo, rawQuery, rawFragment).all { it == null }

        private fun normalised(uri: URI): String {
            val port = if (uri.port == NO_PORT) "" else ":${uri.port}"
            return "https://${uri.host.lowercase()}$port${uri.rawPath.trimEnd('/')}"
        }
    }
}
