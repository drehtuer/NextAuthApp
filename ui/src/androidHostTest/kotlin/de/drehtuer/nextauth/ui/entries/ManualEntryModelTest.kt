package de.drehtuer.nextauth.ui.entries

import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import de.drehtuer.nextauth.domain.otp.OtpAlgorithm
import de.drehtuer.nextauth.domain.vault.ChangeResult
import de.drehtuer.nextauth.domain.vault.EntryProblem
import de.drehtuer.nextauth.domain.vault.StoreResult
import de.drehtuer.nextauth.domain.vault.testVault
import de.drehtuer.nextauth.ui.PASSPHRASE
import de.drehtuer.nextauth.ui.TestPhone
import de.drehtuer.nextauth.ui.navigation.Screen
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestCoroutineScheduler
import org.junit.Test

class ManualEntryModelTest {
    private val phone = TestPhone(testVault()).unlocked()
    private val before = phone.storedVault().entries.size

    private fun typed(key: String = "jbsw y3dp ehpk 3pxp") = phone.run {
        app.open(Screen.ManualEntry)
        model<ManualEntryModel>().also {
            it.provider.setTextAndPlaceCursorAtEnd("GitHub")
            it.key.setTextAndPlaceCursorAtEnd(key)
        }
    }

    @Test
    fun `adds the entry to the vault and shows its code`() {
        val model = typed()
        model.folder = model.folders.first().id
        model.algorithm = OtpAlgorithm.SHA256
        model.digits = 8
        model.add()
        val added = phone.storedVault().entries.last()
        assertEquals("GitHub", added.content.provider)
        assertEquals(model.folders.first().id, added.folder)
        assertEquals(8, added.content.parameters?.digits)
        assertEquals(OtpAlgorithm.SHA256, added.content.parameters?.algorithm)
        assertEquals(Screen.EntryList, phone.screen)
        assertEquals(added.id, phone.model<EntryListModel>().revealed?.entry)

        // Later, the list starts without a visible code again.
        phone.app.open(Screen.ManualEntry)
        phone.app.back()
        assertNull(phone.model<EntryListModel>().revealed)
    }

    @Test
    fun `adds nothing if the input has problems`() {
        val model = typed(key = "1")
        model.add()
        assertEquals(EntryProblem.INVALID_KEY, model.keyProblem.current)
        assertNull(model.nameProblem.current)
        model.adding.save()
        assertEquals(before, phone.storedVault().entries.size)
        assertEquals(Screen.ManualEntry, phone.screen)
    }

    @Test
    fun `an entry with the same key is added only if the user wants it`() {
        typed().add()
        val model = typed()
        model.add()
        assertEquals("GitHub", model.adding.duplicate?.content?.provider)
        assertEquals(before + 1, phone.storedVault().entries.size)
        model.adding.cancel()
        assertNull(model.adding.duplicate)
        model.add()
        model.adding.save()
        assertEquals(before + 2, phone.storedVault().entries.size)
    }

    @Test
    fun `an entry that was not saved is not shown as added`() {
        phone.files.failure = StoreResult.STORAGE_FULL
        val model = typed()
        model.add()
        assertEquals(ChangeResult.STORAGE_FULL, model.adding.failure)
        assertEquals(Screen.ManualEntry, phone.screen)
        assertEquals(before, phone.lock.session.value?.vault?.value?.entries?.size)
        phone.files.failure = null
        model.add()
        assertNull(model.adding.failure)
        assertEquals(Screen.EntryList, phone.screen)
    }

    @Test
    fun `going back asks only if something was typed`() {
        phone.app.open(Screen.ManualEntry)
        phone.app.back()
        assertEquals(Screen.EntryList, phone.screen)
        val model = typed()
        phone.app.back()
        assertTrue(model.isDiscarding)
        model.keep()
        assertFalse(model.isDiscarding)
        assertEquals(Screen.ManualEntry, phone.screen)
        model.discard()
        assertEquals(Screen.EntryList, phone.screen)
        assertEquals(before, phone.storedVault().entries.size)
    }

    @Test
    fun `confirming twice adds one entry, and locking meanwhile reveals nothing`() {
        val work = TestCoroutineScheduler()
        phone.restart()
        phone.storage.dispatcher = StandardTestDispatcher(work)
        val scope = CoroutineScope(Dispatchers.Unconfined)
        scope.launch { phone.lock.unlock(PASSPHRASE) }
        phone.app
        work.advanceUntilIdle()

        val model = typed()
        model.add()
        model.add()
        phone.app.back()
        assertEquals(Screen.ManualEntry, phone.screen)
        phone.lock.lock()
        work.advanceUntilIdle()
        assertEquals(before + 1, phone.storedVault().entries.size)
        assertEquals(Screen.Unlock(), phone.screen)

        scope.launch { phone.lock.unlock(PASSPHRASE) }
        work.advanceUntilIdle()
        assertNull(phone.model<EntryListModel>().revealed)
    }
}
