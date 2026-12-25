package de.drehtuer.nextauth.ui.sync

import de.drehtuer.nextauth.domain.nextcloud.AccountName
import de.drehtuer.nextauth.domain.nextcloud.LoginProblem
import de.drehtuer.nextauth.domain.nextcloud.RemotePath
import de.drehtuer.nextauth.domain.sync.SyncProblem
import de.drehtuer.nextauth.domain.sync.SyncState
import de.drehtuer.nextauth.domain.sync.SyncStatus
import de.drehtuer.nextauth.domain.vault.TEST_TIME
import de.drehtuer.nextauth.ui.common.recentTimeText
import de.drehtuer.nextauth.ui.connect.text
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.days

class SyncTextsTest {
    private val now = TEST_TIME + 1.days
    private val time = recentTimeText(TEST_TIME, now)
    private val offline = SyncState.Failed(SyncProblem.UNREACHABLE)

    private fun look(state: SyncState, waiting: Int = 0, isKnown: Boolean = true) =
        SyncStatus(state, null, RemotePath.DEFAULT, TEST_TIME.takeIf { isKnown }, waiting).look(now)

    @Test
    fun `names the last synchronisation`() {
        val look = look(SyncState.Idle)
        assertEquals("Synced", look.notice.title)
        assertEquals("Yesterday at", look.notice.text.substringBeforeLast(" at ") + " at")
        assertEquals("Nextcloud: synced $time", look.spoken)
        assertEquals("Nextcloud: synced", look(SyncState.Idle, isKnown = false).spoken)
    }

    @Test
    fun `counts what is waiting`() {
        val one = look(SyncState.Idle, waiting = 1)
        assertEquals("1 change is waiting", one.notice.title)
        assertEquals("Nextcloud: 1 change waiting", one.spoken)
        val three = look(SyncState.Idle, waiting = 3)
        assertEquals("3 changes are waiting", three.notice.title)
        assertTrue(three.notice.text.endsWith("Last synced $time."))
        assertEquals(
            "Your Nextcloud no longer accepts this app. 3 changes are waiting.",
            look(SyncState.SignedOut, waiting = 3).notice.text,
        )
        assertEquals("Your Nextcloud no longer accepts this app.", look(SyncState.SignedOut).notice.text)
    }

    @Test
    fun `without a connection only what is known is said`() {
        assertEquals("Your codes work without a connection.", look(offline, isKnown = false).notice.text)
        assertEquals(
            "2 changes will upload later. Your codes work without a connection. Last synced $time.",
            look(offline, waiting = 2).notice.text,
        )
    }

    @Test
    fun `every problem has its own text`() {
        val notices = SyncProblem.entries.map { it.notice(RemotePath.DEFAULT) }
        assertEquals(SyncProblem.entries.size, notices.map { it.title }.distinct().size)
        assertTrue(notices.all { it.text.isNotEmpty() })
        assertTrue(SyncProblem.NOT_A_VAULT.notice(RemotePath.DEFAULT).text.startsWith("NextAuth/auth.kdbx on"))
        assertEquals("Try again later.", SyncProblem.BUSY.notice(null, isConnecting = true).text)
        assertEquals(LoginProblem.entries.size, LoginProblem.entries.map { it.text }.distinct().size)
    }

    @Test
    fun `names account and server`() =
        assertEquals("alice on cloud.example.org", AccountName("https://cloud.example.org", "alice").text)
}
