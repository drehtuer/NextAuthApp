package de.drehtuer.nextauth.ui.entries

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import de.drehtuer.nextauth.ui.common.InfoRow
import de.drehtuer.nextauth.ui.icons.Res
import de.drehtuer.nextauth.ui.icons.ic_image
import de.drehtuer.nextauth.ui.icons.ic_keyboard
import de.drehtuer.nextauth.ui.icons.ic_phone
import de.drehtuer.nextauth.ui.icons.ic_scan
import org.jetbrains.compose.resources.DrawableResource

internal const val IMPORT_FROM_GOOGLE = "Import from Google Authenticator"

/** The ways to add an entry. Each closes the sheet, as [onClose] does without choosing one. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AddSheet(actions: AddActions, onClose: () -> Unit) = ModalBottomSheet(
    onClose,
    // With a large font, half of the screen is too small for all ways.
    sheetState = rememberBottomSheetState(SheetValue.Hidden, setOf(SheetValue.Hidden, SheetValue.Expanded)),
    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
) {
    @Composable
    fun Way(icon: DrawableResource, title: String, text: String, onChoose: () -> Unit) = InfoRow(
        icon,
        title,
        text,
        Modifier.clickable(role = Role.Button) {
            onClose()
            onChoose()
        },
    )
    Column(Modifier.verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, bottom = 16.dp)) {
        Text(
            "Add an entry",
            Modifier.padding(8.dp).semantics { heading() },
            style = MaterialTheme.typography.titleLarge,
        )
        val line = Modifier.padding(start = 56.dp)
        Way(Res.drawable.ic_scan, "Scan a QR code", "The usual way", actions.onScan)
        HorizontalDivider(line)
        Way(Res.drawable.ic_image, "Choose an image", "A screenshot with a QR code", actions.onImage)
        HorizontalDivider(line)
        Way(Res.drawable.ic_keyboard, "Type the key", "If the website shows it as text", actions.onType)
        HorizontalDivider(line)
        Way(Res.drawable.ic_phone, IMPORT_FROM_GOOGLE, "Several entries at once", actions.onImport)
    }
}
