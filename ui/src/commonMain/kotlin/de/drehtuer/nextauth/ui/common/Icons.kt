package de.drehtuer.nextauth.ui.common

import androidx.compose.foundation.Image
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import de.drehtuer.nextauth.ui.icons.Res
import de.drehtuer.nextauth.ui.icons.ic_app
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource

/** An [icon] beside a text that says the same, so a screen reader leaves it out. */
@Composable
internal fun SilentIcon(
    icon: DrawableResource,
    modifier: Modifier = Modifier,
    tint: Color = LocalContentColor.current,
) = Icon(painterResource(icon), contentDescription = null, modifier, tint)

/** The icon of the app. */
@Composable
internal fun AppLogo(modifier: Modifier = Modifier) =
    Image(painterResource(Res.drawable.ic_app), contentDescription = null, modifier)

/** A button that is only an [icon]. The [label] is what a screen reader says. */
@Composable
internal fun IconAction(
    icon: DrawableResource,
    label: String,
    modifier: Modifier = Modifier,
    tint: Color? = null,
    isEnabled: Boolean = true,
    onClick: () -> Unit,
) = IconButton(onClick, modifier, isEnabled) {
    // A disabled button makes the colour around it paler.
    Icon(painterResource(icon), label, tint = tint ?: LocalContentColor.current)
}
