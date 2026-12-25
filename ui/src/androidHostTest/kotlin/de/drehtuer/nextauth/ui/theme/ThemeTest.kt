package de.drehtuer.nextauth.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.runComposeUiTest
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The theme has the values of the Cloudsync tokens. */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
class ThemeTest {
    private class Token<T>(val name: String, val light: Long, val dark: Long, val color: (T) -> Color)

    private val tokens = listOf<Token<ColorScheme>>(
        Token("primary", 0x00639B, 0x99CBFF) { it.primary },
        Token("onPrimary", 0xFFFFFF, 0x003354) { it.onPrimary },
        Token("primaryContainer", 0xCFE5FF, 0x004A76) { it.primaryContainer },
        Token("onPrimaryContainer", 0x001D33, 0xCFE5FF) { it.onPrimaryContainer },
        Token("secondary", 0x8A5100, 0xFFB870) { it.secondary },
        Token("onSecondary", 0xFFFFFF, 0x4A2800) { it.onSecondary },
        Token("secondaryContainer", 0xFFDCBE, 0x693C00) { it.secondaryContainer },
        Token("onSecondaryContainer", 0x2C1600, 0xFFDCBE) { it.onSecondaryContainer },
        Token("background", 0xF8F8F8, 0x121212) { it.background },
        Token("surface", 0xF8F8F8, 0x121212) { it.surface },
        Token("onBackground", 0x1B1B1B, 0xE6E6E6) { it.onBackground },
        Token("onSurface", 0x1B1B1B, 0xE6E6E6) { it.onSurface },
        Token("surfaceContainer", 0xEDEDED, 0x1E1E1E) { it.surfaceContainer },
        Token("surfaceContainerHigh", 0xE4E4E4, 0x2A2A2A) { it.surfaceContainerHigh },
        Token("surfaceVariant", 0xE2E2E2, 0x303030) { it.surfaceVariant },
        Token("onSurfaceVariant", 0x474747, 0xC6C6C6) { it.onSurfaceVariant },
        Token("outline", 0x767676, 0x929292) { it.outline },
        Token("outlineVariant", 0xC6C6C6, 0x474747) { it.outlineVariant },
        Token("inverseSurface", 0x303030, 0xE6E6E6) { it.inverseSurface },
        Token("inverseOnSurface", 0xF1F1F1, 0x303030) { it.inverseOnSurface },
        Token("inversePrimary", 0x99CBFF, 0x00639B) { it.inversePrimary },
        Token("error", 0xA3161A, 0xFF8E84) { it.error },
        Token("onError", 0xFFFFFF, 0x690005) { it.onError },
        Token("errorContainer", 0xFFDAD6, 0x93000A) { it.errorContainer },
        Token("onErrorContainer", 0x410002, 0xFFDAD6) { it.onErrorContainer },
    )

    private val syncTokens = listOf<Token<SyncColors>>(
        Token("sync-ok", 0x1E6E3C, 0x7FD99A) { it.ok },
        Token("sync-ok-container", 0xC8EFD2, 0x0B3D1E) { it.okContainer },
        Token("on-sync-ok-container", 0x0B3D1E, 0xC8EFD2) { it.onOkContainer },
        Token("sync-offline", 0x5E5E5E, 0xABABAB) { it.offline },
        Token("sync-offline-container", 0xE4E4E4, 0x303030) { it.offlineContainer },
        Token("on-sync-offline-container", 0x1B1B1B, 0xE6E6E6) { it.onOfflineContainer },
    )

    @Test
    fun `the light theme has the colours of Cloudsync`() = assertColors(darkTheme = false)

    @Test
    fun `the dark theme has the colours of Cloudsync`() = assertColors(darkTheme = true)

    @Test
    @Config(qualifiers = "notnight")
    fun `the theme is light when the system is`() = assertEquals(
        LightColors.surface,
        colorsOf {
            NextAuthTheme { it() }
        }.first.surface,
    )

    @Test
    @Config(qualifiers = "night")
    fun `the theme is dark when the system is`() = assertEquals(
        DarkColors.surface,
        colorsOf {
            NextAuthTheme { it() }
        }.first.surface,
    )

    @Test
    fun `text can be read on its background`() {
        for (colors in listOf(LightColors, DarkColors)) {
            val pairs = listOf(
                colors.onSurface to colors.surface,
                colors.onSurfaceVariant to colors.surface,
                colors.onSurfaceVariant to colors.surfaceContainerHigh,
                colors.primary to colors.surface,
                colors.onPrimary to colors.primary,
                colors.onPrimaryContainer to colors.primaryContainer,
                colors.onSecondaryContainer to colors.secondaryContainer,
                colors.error to colors.surface,
                colors.onErrorContainer to colors.errorContainer,
                colors.inverseOnSurface to colors.inverseSurface,
            )
            for ((text, background) in pairs) assertTrue(contrast(text, background) >= 4.5, "$text on $background")
        }
    }

    @Test
    fun `text can be read on the colours of the synchronisation`() {
        for (colors in listOf(LightSyncColors, DarkSyncColors)) {
            assertTrue(contrast(colors.onOkContainer, colors.okContainer) >= 4.5)
            assertTrue(contrast(colors.onOfflineContainer, colors.offlineContainer) >= 4.5)
        }
    }

    @Test
    fun `the text styles have the sizes of the design`() {
        val sizes = CloudsyncTypography.run {
            listOf(
                headlineLarge,
                headlineMedium,
                titleLarge,
                titleMedium,
                bodyLarge,
                bodyMedium,
                labelLarge,
                labelMedium,
            )
        }.map { it.fontSize.value to it.lineHeight.value }
        assertEquals(
            listOf(32 to 40, 28 to 36, 22 to 28, 18 to 24, 16 to 24, 14 to 20, 14 to 20, 12 to 16),
            sizes.map {
                it.first.toInt() to it.second.toInt()
            },
        )
    }

    private fun assertColors(darkTheme: Boolean) {
        val (colors, syncColors) = colorsOf { NextAuthTheme(darkTheme) { it() } }
        fun <T> check(token: Token<T>, from: T) {
            val expected = Color(0xFF000000 or if (darkTheme) token.dark else token.light)
            assertEquals(expected, token.color(from), token.name)
        }
        for (token in tokens) check(token, colors)
        for (token in syncTokens) check(token, syncColors)
    }

    private fun colorsOf(theme: @Composable (@Composable () -> Unit) -> Unit): Pair<ColorScheme, SyncColors> {
        lateinit var colors: Pair<ColorScheme, SyncColors>
        runComposeUiTest {
            setContent { theme { colors = MaterialTheme.colorScheme to LocalSyncColors.current } }
        }
        return colors
    }

    private fun contrast(one: Color, other: Color): Double {
        val (dark, light) = listOf(one.luminance(), other.luminance()).sorted()
        return (light + 0.05) / (dark + 0.05)
    }
}
