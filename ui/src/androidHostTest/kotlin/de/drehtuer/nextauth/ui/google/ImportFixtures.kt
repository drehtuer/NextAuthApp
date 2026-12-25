package de.drehtuer.nextauth.ui.google

import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import de.drehtuer.nextauth.domain.google.ExportWriter
import de.drehtuer.nextauth.domain.google.export
import de.drehtuer.nextauth.domain.google.exportUri
import de.drehtuer.nextauth.domain.google.exportedEntry
import de.drehtuer.nextauth.domain.qr.FoundCode
import de.drehtuer.nextauth.domain.qr.PicturePoint
import de.drehtuer.nextauth.ui.TestPhone
import de.drehtuer.nextauth.ui.click
import de.drehtuer.nextauth.ui.navigation.Screen
import de.drehtuer.nextauth.ui.showApp

/** An entry of an export with a made-up key. */
internal fun entryOf(provider: String): ExportWriter =
    exportedEntry("alice", provider, key = "key of $provider".encodeToByteArray())

/** The text of a QR code of an export with these entries. */
internal fun codeOf(vararg entries: ExportWriter, index: Long = 0, count: Long = 1, id: Long = 7): String =
    exportUri(export(*entries, index = index, count = count, id = id))

/** One of three codes, with the entry "Entry {index}". */
internal fun oneOfThree(index: Long, id: Long = 7) = codeOf(entryOf("Entry $index"), index = index, count = 3, id = id)

@OptIn(ExperimentalTestApi::class)
internal fun TestPhone.onImport(test: ComposeUiTest.() -> Unit) {
    app.open(Screen.GoogleImport)
    showApp(this, test)
}

/** Shows a QR code to the camera and taps it. */
@OptIn(ExperimentalTestApi::class)
internal fun ComposeUiTest.scan(phone: TestPhone, text: String) {
    val corners = listOf(10f to 10f, 110f to 10f, 110f to 110f, 10f to 110f).map { (x, y) -> PicturePoint(x, y) }
    onNodeWithText("Camera picture").performScrollTo()
    runOnIdle { phone.showToCamera(listOf(FoundCode(text, corners))) }
    // The one before stays for a moment.
    onAllNodesWithContentDescription("Use this QR code").onLast().performClick()
    waitForIdle()
}

@OptIn(ExperimentalTestApi::class)
internal fun ComposeUiTest.press(text: String) {
    click(text)
    waitForIdle()
}
