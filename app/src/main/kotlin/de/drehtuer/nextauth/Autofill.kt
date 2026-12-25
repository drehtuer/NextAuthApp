package de.drehtuer.nextauth

import android.view.View
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.platform.LocalView

/** Keeps the window that this is shown in out of autofill, so that no password manager offers to store a passphrase. */
@Composable
fun KeepFromAutofill() {
    val view = LocalView.current
    SideEffect { view.rootView.importantForAutofill = View.IMPORTANT_FOR_AUTOFILL_NO_EXCLUDE_DESCENDANTS }
}
