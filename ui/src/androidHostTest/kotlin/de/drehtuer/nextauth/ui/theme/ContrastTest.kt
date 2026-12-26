package de.drehtuer.nextauth.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import kotlin.test.Test
import kotlin.test.assertTrue

/** The colours that the screens combine can be told apart, in light and dark. */
class ContrastTest {
    @Test
    fun `text can be read on its background`() {
        for (colors in listOf(LightColors, DarkColors)) {
            val surfaces = listOf(colors.surface, colors.surfaceContainer, colors.surfaceContainerHigh)
            val onSurfaces = colors.run { listOf(onSurface, onSurfaceVariant, primary, secondary, error) }
            val pairs = onSurfaces.flatMap { text -> surfaces.map { text to it } } + listOf(
                colors.onSurfaceVariant to colors.surfaceVariant,
                colors.onSurfaceVariant to colors.primaryContainer,
                colors.onPrimary to colors.primary,
                colors.onError to colors.error,
                colors.onPrimaryContainer to colors.primaryContainer,
                colors.onSecondaryContainer to colors.secondaryContainer,
                colors.onErrorContainer to colors.errorContainer,
                colors.inverseOnSurface to colors.inverseSurface,
                colors.inversePrimary to colors.inverseSurface,
            )
            for ((text, background) in pairs) assertTrue(contrast(text, background) >= 4.5, "$text on $background")
        }
    }

    @Test
    fun `the edges of controls can be seen`() {
        for (colors in listOf(LightColors, DarkColors)) {
            for (surface in listOf(colors.surface, colors.surfaceContainer, colors.surfaceContainerHigh)) {
                assertTrue(contrast(colors.outline, surface) >= 3, "$surface")
            }
        }
    }

    @Test
    fun `text can be read on the colours of the synchronisation`() {
        for (colors in listOf(LightSyncColors, DarkSyncColors)) {
            assertTrue(contrast(colors.onOkContainer, colors.okContainer) >= 4.5)
            assertTrue(contrast(colors.onOfflineContainer, colors.offlineContainer) >= 4.5)
        }
    }

    private fun contrast(one: Color, other: Color): Double {
        val (dark, light) = listOf(one.luminance(), other.luminance()).sorted()
        return (light + 0.05) / (dark + 0.05)
    }
}
