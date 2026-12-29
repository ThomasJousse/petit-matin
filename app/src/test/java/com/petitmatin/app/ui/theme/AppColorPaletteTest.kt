package com.petitmatin.app.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import com.petitmatin.app.data.preferences.AppColorPalette
import com.petitmatin.app.ui.components.emojiPickerThemeRes
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.max
import kotlin.math.min

class AppColorPaletteTest {

    @Test
    fun fromStoredResolvesKnownPalettesAndFallsBackToAubePeche() {
        assertEquals(AppColorPalette.AUBE_PECHE, AppColorPalette.fromStored("AUBE_PECHE"))
        assertEquals(AppColorPalette.SAUGE_FORET, AppColorPalette.fromStored("SAUGE_FORET"))
        assertEquals(AppColorPalette.LAVANDE_SOIR, AppColorPalette.fromStored("LAVANDE_SOIR"))
        assertEquals(AppColorPalette.SABLE_CHAUD, AppColorPalette.fromStored("SABLE_CHAUD"))
        assertEquals(AppColorPalette.AUBE_PECHE, AppColorPalette.fromStored(null))
        assertEquals(AppColorPalette.AUBE_PECHE, AppColorPalette.fromStored(""))
        assertEquals(AppColorPalette.AUBE_PECHE, AppColorPalette.fromStored("UNKNOWN_PALETTE"))
    }

    @Test
    fun aubePechePreservesOriginalBrandColors() {
        val light = colorSchemeFor(AppColorPalette.AUBE_PECHE, darkTheme = false)
        assertEquals(WarmTerracotta, light.primary)
        assertEquals(CreamBackground, light.background)
        assertEquals(IvorySurface, light.surface)
        assertEquals(WarmEspresso, light.onBackground)

        val dark = colorSchemeFor(AppColorPalette.AUBE_PECHE, darkTheme = true)
        assertEquals(DarkApricotPrimary, dark.primary)
        assertEquals(DarkCocoaBackground, dark.background)
        assertEquals(DarkCocoaSurface, dark.surface)
        assertEquals(DarkCreamText, dark.onBackground)
    }

    @Test
    fun allFourPalettesProvideDistinctLightAndDarkSchemes() {
        assertEquals(4, AppColorPalette.entries.size)

        val lightPrimaries = AppColorPalette.entries.map { colorSchemeFor(it, darkTheme = false).primary }.toSet()
        val darkPrimaries = AppColorPalette.entries.map { colorSchemeFor(it, darkTheme = true).primary }.toSet()
        val lightBackgrounds = AppColorPalette.entries.map { colorSchemeFor(it, darkTheme = false).background }.toSet()
        val darkBackgrounds = AppColorPalette.entries.map { colorSchemeFor(it, darkTheme = true).background }.toSet()

        assertEquals(4, lightPrimaries.size)
        assertEquals(4, darkPrimaries.size)
        assertEquals(4, lightBackgrounds.size)
        assertEquals(4, darkBackgrounds.size)

        AppColorPalette.entries.forEach { palette ->
            val light = colorSchemeFor(palette, darkTheme = false)
            val dark = colorSchemeFor(palette, darkTheme = true)
            assertNotEquals(light.background, dark.background)
            assertNotEquals(light.primary, dark.primary)
            assertTrue("${palette.name} light background should be bright", light.background.luminance() > 0.8f)
            assertTrue("${palette.name} dark background should be dark", dark.background.luminance() < 0.05f)
        }
    }

    @Test
    fun palettePreviewColorsMatchResolvedColorSchemes() {
        AppColorPalette.entries.forEach { palette ->
            listOf(false, true).forEach { dark ->
                val scheme = colorSchemeFor(palette, darkTheme = dark)
                val preview = palettePreviewColors(palette, darkTheme = dark)
                assertEquals(scheme.background, preview.background)
                assertEquals(scheme.surfaceVariant, preview.surfaceVariant)
                assertEquals(scheme.primary, preview.primary)
                assertEquals(scheme.secondary, preview.secondary)
                assertEquals(scheme.tertiary, preview.tertiary)
                assertEquals(scheme.onBackground, preview.onBackground)
            }
        }
    }

    @Test
    fun allPalettesMaintainReadableTextContrastInLightAndDarkModes() {
        AppColorPalette.entries.forEach { palette ->
            listOf(false, true).forEach { dark ->
                val scheme = colorSchemeFor(palette, darkTheme = dark)
                val mode = if (dark) "dark" else "light"

                assertContrastAtLeast("${palette.name}/$mode onBackground/background", scheme.onBackground, scheme.background, 7.0)
                assertContrastAtLeast("${palette.name}/$mode onSurface/surface", scheme.onSurface, scheme.surface, 7.0)
                assertContrastAtLeast("${palette.name}/$mode onSurfaceVariant/surfaceVariant", scheme.onSurfaceVariant, scheme.surfaceVariant, 4.5)
                assertContrastAtLeast("${palette.name}/$mode onPrimaryContainer/primaryContainer", scheme.onPrimaryContainer, scheme.primaryContainer, 7.0)
                assertContrastAtLeast("${palette.name}/$mode onSecondaryContainer/secondaryContainer", scheme.onSecondaryContainer, scheme.secondaryContainer, 7.0)
                assertContrastAtLeast("${palette.name}/$mode onErrorContainer/errorContainer", scheme.onErrorContainer, scheme.errorContainer, 7.0)
            }
        }
    }

    private fun assertContrastAtLeast(label: String, fg: Color, bg: Color, minRatio: Double) {
        val l1 = fg.luminance().toDouble()
        val l2 = bg.luminance().toDouble()
        val ratio = (max(l1, l2) + 0.05) / (min(l1, l2) + 0.05)
        assertTrue("$label contrast ratio was %.2f, expected >= %.1f".format(ratio, minRatio), ratio >= minRatio)
    }

    @Test
    fun emojiPickerResolvesDistinctThemeForEveryPaletteAndMode() {
        val resolvedThemes = AppColorPalette.entries.flatMap { palette ->
            listOf(false, true).map { dark ->
                emojiPickerThemeRes(palette, isDarkTheme = dark)
            }
        }
        assertEquals(8, resolvedThemes.toSet().size)
        assertTrue(resolvedThemes.all { it != 0 })
    }
}
