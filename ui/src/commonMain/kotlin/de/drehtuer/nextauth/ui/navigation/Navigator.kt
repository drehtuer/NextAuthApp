package de.drehtuer.nextauth.ui.navigation

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/** Holds the current screen. It belongs to the process, so that turning the phone keeps the screen. */
class Navigator(start: Screen) {
    private val current = MutableStateFlow(start)

    val screen: StateFlow<Screen> = current.asStateFlow()

    fun dispatch(event: NavigationEvent) = current.update { it.after(event) }
}
