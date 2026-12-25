package de.drehtuer.nextauth.ui.common

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** What is wrong with the content of [fields]. It is gone as soon as the user changes one of them. */
class TypedProblem<T : Any>(private vararg val fields: TextFieldState) {
    private var found by mutableStateOf<T?>(null)
    private var typed by mutableStateOf(emptyList<String>())

    var current: T?
        get() = found.takeIf { typed == texts() }
        set(value) {
            typed = texts()
            found = value
        }

    private fun texts() = fields.map { it.text.toString() }
}
