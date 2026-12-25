package de.drehtuer.nextauth.domain.nextcloud

import kotlin.test.assertEquals
import org.junit.jupiter.api.Test

class ServerAddressTest {
    @Test
    fun `addresses are accepted with and without https and normalised`() {
        for ((input, url) in listOf(
            "https://cloud.example.org" to "https://cloud.example.org",
            "cloud.example.org" to "https://cloud.example.org",
            "  cloud.example.org \n" to "https://cloud.example.org",
            "HTTPS://Cloud.Example.ORG/" to "https://cloud.example.org",
            "https://example.org/NextCloud//" to "https://example.org/NextCloud",
            "cloud.example.org:8443/nextcloud" to "https://cloud.example.org:8443/nextcloud",
            "cloud.example.org:65535" to "https://cloud.example.org:65535",
            "https://192.0.2.10" to "https://192.0.2.10",
            "https://[2001:db8::1]:8443" to "https://[2001:db8::1]:8443",
        )) {
            assertEquals(ServerAddress.Valid(url), ServerAddress.parse(input), input)
        }
    }

    @Test
    fun `every other scheme is refused`() {
        for (input in listOf("http://cloud.example.org", "HTTP://cloud.example.org", "ftp://cloud.example.org")) {
            assertEquals(ServerAddress.Invalid(LoginProblem.NOT_HTTPS), ServerAddress.parse(input), input)
        }
    }

    @Test
    fun `an empty address is refused`() {
        for (input in listOf("", " \t")) {
            assertEquals(ServerAddress.Invalid(LoginProblem.EMPTY_ADDRESS), ServerAddress.parse(input))
        }
    }

    @Test
    fun `what is no address of a server is refused`() {
        for (input in listOf(
            "https://", "https:///path", "cloud example.org", "https://cloud.example.org/?a=1",
            "https://cloud.example.org/#top", "https://alice@cloud.example.org", "https://[broken", "://x",
            "https://cloud.example.org:port", "https://cloud.example.org:0", "cloud.example.org:65536",
            "cloud.example.org:99999",
        )) {
            assertEquals(ServerAddress.Invalid(LoginProblem.MALFORMED_ADDRESS), ServerAddress.parse(input), input)
        }
    }
}
