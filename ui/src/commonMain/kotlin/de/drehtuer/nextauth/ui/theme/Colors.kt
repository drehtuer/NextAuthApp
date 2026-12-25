package de.drehtuer.nextauth.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

/*
 * The colours of the Cloudsync design system (https://claude.ai/artifact/X3aFsDXLL1qTFopup2nsA4), mapped to Material 3
 * as in NextRss. They are fixed; the colours of the wallpaper are not used.
 */

val LightColors: ColorScheme = lightColorScheme(
    primary = Color(0xFF00639B),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFCFE5FF),
    onPrimaryContainer = Color(0xFF001D33),
    secondary = Color(0xFF8A5100),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFFFDCBE),
    onSecondaryContainer = Color(0xFF2C1600),
    background = Color(0xFFF8F8F8),
    onBackground = Color(0xFF1B1B1B),
    surface = Color(0xFFF8F8F8),
    onSurface = Color(0xFF1B1B1B),
    surfaceVariant = Color(0xFFE2E2E2),
    onSurfaceVariant = Color(0xFF474747),
    surfaceContainerLowest = Color(0xFFF8F8F8),
    surfaceContainerLow = Color(0xFFEDEDED),
    surfaceContainer = Color(0xFFEDEDED),
    surfaceContainerHigh = Color(0xFFE4E4E4),
    surfaceContainerHighest = Color(0xFFE4E4E4),
    outline = Color(0xFF767676),
    outlineVariant = Color(0xFFC6C6C6),
    inverseSurface = Color(0xFF303030),
    inverseOnSurface = Color(0xFFF1F1F1),
    inversePrimary = Color(0xFF99CBFF),
    error = Color(0xFFA3161A),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF410002),
    scrim = Color(0xFF000000),
)

val DarkColors: ColorScheme = darkColorScheme(
    primary = Color(0xFF99CBFF),
    onPrimary = Color(0xFF003354),
    primaryContainer = Color(0xFF004A76),
    onPrimaryContainer = Color(0xFFCFE5FF),
    secondary = Color(0xFFFFB870),
    onSecondary = Color(0xFF4A2800),
    secondaryContainer = Color(0xFF693C00),
    onSecondaryContainer = Color(0xFFFFDCBE),
    background = Color(0xFF121212),
    onBackground = Color(0xFFE6E6E6),
    surface = Color(0xFF121212),
    onSurface = Color(0xFFE6E6E6),
    surfaceVariant = Color(0xFF303030),
    onSurfaceVariant = Color(0xFFC6C6C6),
    surfaceContainerLowest = Color(0xFF121212),
    surfaceContainerLow = Color(0xFF1E1E1E),
    surfaceContainer = Color(0xFF1E1E1E),
    surfaceContainerHigh = Color(0xFF2A2A2A),
    surfaceContainerHighest = Color(0xFF2A2A2A),
    outline = Color(0xFF929292),
    outlineVariant = Color(0xFF474747),
    inverseSurface = Color(0xFFE6E6E6),
    inverseOnSurface = Color(0xFF303030),
    inversePrimary = Color(0xFF00639B),
    error = Color(0xFFFF8E84),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6),
    scrim = Color(0xFF000000),
)

/** Cloudsync's colours for the state of the synchronisation, which Material 3 has no roles for. */
@Immutable
data class SyncColors(
    val ok: Color,
    val okContainer: Color,
    val onOkContainer: Color,
    val offline: Color,
    val offlineContainer: Color,
    val onOfflineContainer: Color,
)

val LightSyncColors = SyncColors(
    ok = Color(0xFF1E6E3C),
    okContainer = Color(0xFFC8EFD2),
    onOkContainer = Color(0xFF0B3D1E),
    offline = Color(0xFF5E5E5E),
    offlineContainer = Color(0xFFE4E4E4),
    onOfflineContainer = Color(0xFF1B1B1B),
)

val DarkSyncColors = SyncColors(
    ok = Color(0xFF7FD99A),
    okContainer = Color(0xFF0B3D1E),
    onOkContainer = Color(0xFFC8EFD2),
    offline = Color(0xFFABABAB),
    offlineContainer = Color(0xFF303030),
    onOfflineContainer = Color(0xFFE6E6E6),
)
