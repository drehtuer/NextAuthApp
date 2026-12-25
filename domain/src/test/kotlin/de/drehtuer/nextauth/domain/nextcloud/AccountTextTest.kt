package de.drehtuer.nextauth.domain.nextcloud

import kotlin.test.Test
import kotlin.test.assertEquals

class AccountTextTest {
    private val server = TEST_ACCOUNT.serverUrl

    @Test
    fun `the text of an account hides who the user is and the app password`() {
        assertEquals("NextcloudAccount(serverUrl=$server)", TEST_ACCOUNT.toString())
        assertEquals("AccountName(serverUrl=$server)", AccountName(server, TEST_ACCOUNT.loginName).toString())
    }

    @Test
    fun `the text of a started login hides its addresses and the token`() =
        assertEquals("LoginStart(hidden)", TEST_LOGIN.toString())
}
