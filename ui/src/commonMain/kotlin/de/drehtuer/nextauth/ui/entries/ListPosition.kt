package de.drehtuer.nextauth.ui.entries

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** Where the user is in the list. It stays the same while the user looks at another screen, until the app is locked. */
class ListPosition {
    /** What the user searches for, or null if nothing is searched. */
    var search by mutableStateOf<TextFieldState?>(null)
}
