package de.drehtuer.nextauth.ui

import de.drehtuer.nextauth.ui.navigation.Screen

/** What the user has entered on one screen, and what became of it. It is gone when the user leaves the screen. */
interface ScreenModel {
    /** Whether something is running that decides on the next screen, so that the user cannot leave before. */
    val isBusy: Boolean get() = false

    /** Whether going back stays on this screen, for example to undo its first step. */
    val hasStepBack: Boolean get() = false

    fun stepBack() = Unit

    /** The user has left the app, which may still be unlocked on return. */
    fun left() = Unit
}

/** A [screen] with its [model], which is null if the screen has no state of its own. */
class ShownScreen(val screen: Screen, val model: ScreenModel? = null)
