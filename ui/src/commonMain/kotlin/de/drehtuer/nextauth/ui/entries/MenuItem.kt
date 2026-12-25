package de.drehtuer.nextauth.ui.entries

import org.jetbrains.compose.resources.DrawableResource

/** An action in the menu "More". */
internal class MenuItem(val text: String, val icon: DrawableResource, val onClick: () -> Unit)
