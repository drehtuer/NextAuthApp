package de.drehtuer.nextauth.ui.connect

import de.drehtuer.nextauth.domain.nextcloud.ConnectProblem
import de.drehtuer.nextauth.domain.sync.SyncProblem
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull

class ConnectTextsTest {
    private fun text(problem: ConnectProblem, isPhoneEmpty: Boolean) =
        problem.notice(null, "https://cloud.example.org", isPhoneEmpty)

    @Test
    fun `an empty phone has no vault that is complete`() {
        for (problem in SyncProblem.entries) {
            val notice = checkNotNull(text(ConnectProblem.Other(problem), isPhoneEmpty = true))
            if (problem != SyncProblem.SERVER_STORAGE_FULL) {
                assertFalse("Your vault on this phone" in notice.text, problem.name)
            }
        }
        assertEquals(
            "It was not changed. Your vault on this phone is complete.",
            text(ConnectProblem.Other(SyncProblem.DAMAGED_FILE), isPhoneEmpty = false)?.text,
        )
    }

    @Test
    fun `problems of a field are not said twice`() {
        assertNull(text(ConnectProblem.InvalidPath, isPhoneEmpty = true))
        assertNull(text(ConnectProblem.WrongPassphrase, isPhoneEmpty = false))
    }
}
