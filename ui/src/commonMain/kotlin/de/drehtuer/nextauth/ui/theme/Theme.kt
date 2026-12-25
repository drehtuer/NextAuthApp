package de.drehtuer.nextauth.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** The [SyncColors] of the current theme. */
val LocalSyncColors = staticCompositionLocalOf { LightSyncColors }

private fun TextStyle.sized(size: Int, lineHeight: Int, weight: FontWeight) =
    copy(fontSize = size.sp, lineHeight = lineHeight.sp, fontWeight = weight)

/** The text styles of the design in the system font. The others keep the values of Material 3. */
internal val CloudsyncTypography = Typography().run {
    copy(
        headlineLarge = headlineLarge.sized(32, 40, FontWeight.Normal),
        headlineMedium = headlineMedium.sized(28, 36, FontWeight.Normal),
        titleLarge = titleLarge.sized(22, 28, FontWeight.Normal),
        titleMedium = titleMedium.sized(18, 24, FontWeight.Medium),
        bodyLarge = bodyLarge.sized(16, 24, FontWeight.Normal),
        bodyMedium = bodyMedium.sized(14, 20, FontWeight.Normal),
        labelLarge = labelLarge.sized(14, 20, FontWeight.Medium),
        labelMedium = labelMedium.sized(12, 16, FontWeight.Medium),
    )
}

/** The digits of a code. They have the same width, so that the code does not move when it changes. */
internal val CodeStyle =
    TextStyle(fontSize = 26.sp, lineHeight = 28.sp, fontWeight = FontWeight.Medium, fontFeatureSettings = "tnum")

internal val CloudsyncShapes = Shapes(
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

/** Cloudsync as in the design handoff (design.md, D10), light or dark like the system. */
@Composable
fun NextAuthTheme(darkTheme: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalSyncColors provides if (darkTheme) DarkSyncColors else LightSyncColors) {
        MaterialTheme(
            colorScheme = if (darkTheme) DarkColors else LightColors,
            typography = CloudsyncTypography,
            shapes = CloudsyncShapes,
            content = content,
        )
    }
}
