package de.drehtuer.nextauth.ui.common

import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf

/**
 * What the platform does with the window that a text field is in. Each text field calls it, because a dialog or sheet
 * is a window of its own.
 */
val LocalFieldWindow = staticCompositionLocalOf<@Composable () -> Unit> { {} }
