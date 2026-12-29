package com.petitmatin.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.petitmatin.app.data.preferences.AppColorPalette
import com.petitmatin.app.data.preferences.ThemeMode

// Palette 1 : "Aube pêche" — chaleureuse, pastel, mignonne et douce au réveil
val CreamBackground = Color(0xFFFFF8F1)
val IvorySurface = Color(0xFFFFFFFF)
val PeachTintSurface = Color(0xFFFDF0E2)
val WarmTerracotta = Color(0xFFD87A56)
val SoftPeachContainer = Color(0xFFFFE2D3)
val DeepTerracottaText = Color(0xFF5A2714)
val SoftSage = Color(0xFF6B9982)
val SoftSageContainer = Color(0xFFDDEDE4)
val DeepSageText = Color(0xFF1F4533)
val WarmHoney = Color(0xFFE7AF5B)
val SoftHoneyContainer = Color(0xFFFFF0CE)
val DeepHoneyText = Color(0xFF563B0C)
val WarmEspresso = Color(0xFF3E2D24)
val WarmCocoa = Color(0xFF7B675D)
val WarmOutline = Color(0xFFE8D7C8)
val SoftRoseError = Color(0xFFC95C5C)

// Palette 1 sombre : "Aube pêche (nuit)" — confortable dans la pénombre du matin
val DarkCocoaBackground = Color(0xFF1D1715)
val DarkCocoaSurface = Color(0xFF28201D)
val DarkCocoaVariant = Color(0xFF362C27)
val DarkApricotPrimary = Color(0xFFF2A582)
val DarkApricotContainer = Color(0xFF68331D)
val DarkSageSecondary = Color(0xFF9AC7B0)
val DarkSageContainer = Color(0xFF284738)
val DarkHoneyTertiary = Color(0xFFF4C87B)
val DarkHoneyContainer = Color(0xFF533C15)
val DarkCreamText = Color(0xFFF6ECE2)
val DarkMutedText = Color(0xFFC8B6A9)
val DarkWarmOutline = Color(0xFF52433B)

private val AubePecheLightColors = lightColorScheme(
    primary = WarmTerracotta,
    onPrimary = Color.White,
    primaryContainer = SoftPeachContainer,
    onPrimaryContainer = DeepTerracottaText,
    secondary = SoftSage,
    onSecondary = Color.White,
    secondaryContainer = SoftSageContainer,
    onSecondaryContainer = DeepSageText,
    tertiary = WarmHoney,
    onTertiary = Color.White,
    tertiaryContainer = SoftHoneyContainer,
    onTertiaryContainer = DeepHoneyText,
    background = CreamBackground,
    onBackground = WarmEspresso,
    surface = IvorySurface,
    onSurface = WarmEspresso,
    surfaceVariant = PeachTintSurface,
    onSurfaceVariant = WarmCocoa,
    outline = WarmOutline,
    outlineVariant = Color(0xFFF1E3D6),
    error = SoftRoseError,
    onError = Color.White,
    errorContainer = Color(0xFFFCE4E4),
    onErrorContainer = Color(0xFF5B1B1B),
)

private val AubePecheDarkColors = darkColorScheme(
    primary = DarkApricotPrimary,
    onPrimary = Color(0xFF471C0A),
    primaryContainer = DarkApricotContainer,
    onPrimaryContainer = Color(0xFFFFDFD0),
    secondary = DarkSageSecondary,
    onSecondary = Color(0xFF123726),
    secondaryContainer = DarkSageContainer,
    onSecondaryContainer = Color(0xFFD7EFE2),
    tertiary = DarkHoneyTertiary,
    onTertiary = Color(0xFF412D06),
    tertiaryContainer = DarkHoneyContainer,
    onTertiaryContainer = Color(0xFFFFEFC9),
    background = DarkCocoaBackground,
    onBackground = DarkCreamText,
    surface = DarkCocoaSurface,
    onSurface = DarkCreamText,
    surfaceVariant = DarkCocoaVariant,
    onSurfaceVariant = DarkMutedText,
    outline = DarkWarmOutline,
    outlineVariant = Color(0xFF3E332D),
    error = Color(0xFFF29B9B),
    onError = Color(0xFF561515),
    errorContainer = Color(0xFF5B2323),
    onErrorContainer = Color(0xFFFFDADA),
)

// Palette 2 : "Sauge & forêt" — fraîcheur végétale, mousse douce et lumière filtrée
private val SaugeForetLightColors = lightColorScheme(
    primary = Color(0xFF4B7F65),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD8ECE1),
    onPrimaryContainer = Color(0xFF163B29),
    secondary = Color(0xFF7D6F56),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFEEE8DC),
    onSecondaryContainer = Color(0xFF3C3220),
    tertiary = Color(0xFFB78442),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFFAECD5),
    onTertiaryContainer = Color(0xFF4D320E),
    background = Color(0xFFF4FAF6),
    onBackground = Color(0xFF203028),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF203028),
    surfaceVariant = Color(0xFFE7F1EB),
    onSurfaceVariant = Color(0xFF52665B),
    outline = Color(0xFFC9DBD0),
    outlineVariant = Color(0xFFDFECE4),
    error = Color(0xFFC45959),
    onError = Color.White,
    errorContainer = Color(0xFFFCE4E4),
    onErrorContainer = Color(0xFF5A1A1A),
)

private val SaugeForetDarkColors = darkColorScheme(
    primary = Color(0xFF8EC4A6),
    onPrimary = Color(0xFF0F3422),
    primaryContainer = Color(0xFF234B37),
    onPrimaryContainer = Color(0xFFD5F0E1),
    secondary = Color(0xFFC8B99E),
    onSecondary = Color(0xFF342A19),
    secondaryContainer = Color(0xFF473D2B),
    onSecondaryContainer = Color(0xFFEDE4D3),
    tertiary = Color(0xFFE9BF7E),
    onTertiary = Color(0xFF3E2908),
    tertiaryContainer = Color(0xFF563E17),
    onTertiaryContainer = Color(0xFFFBE9C8),
    background = Color(0xFF141B17),
    onBackground = Color(0xFFEAF3ED),
    surface = Color(0xFF1D2621),
    onSurface = Color(0xFFEAF3ED),
    surfaceVariant = Color(0xFF28342E),
    onSurfaceVariant = Color(0xFFB3C4BA),
    outline = Color(0xFF3F5147),
    outlineVariant = Color(0xFF303E36),
    error = Color(0xFFF29B9B),
    onError = Color(0xFF561515),
    errorContainer = Color(0xFF5B2323),
    onErrorContainer = Color(0xFFFFDADA),
)

// Palette 3 : "Lavande du soir" — calme feutré, brume lilas et douceur nocturne
private val LavandeSoirLightColors = lightColorScheme(
    primary = Color(0xFF7663A0),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFEAE2F8),
    onPrimaryContainer = Color(0xFF312250),
    secondary = Color(0xFFA46A7E),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFF6E2E9),
    onSecondaryContainer = Color(0xFF4C2231),
    tertiary = Color(0xFF5C8290),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFDCEBF1),
    onTertiaryContainer = Color(0xFF1B3944),
    background = Color(0xFFFAF7FD),
    onBackground = Color(0xFF2B2337),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF2B2337),
    surfaceVariant = Color(0xFFF0EAF8),
    onSurfaceVariant = Color(0xFF635975),
    outline = Color(0xFFDBD0EB),
    outlineVariant = Color(0xFFEAE3F5),
    error = Color(0xFFC55868),
    onError = Color.White,
    errorContainer = Color(0xFFFCE4E8),
    onErrorContainer = Color(0xFF5B1924),
)

private val LavandeSoirDarkColors = darkColorScheme(
    primary = Color(0xFFC2B0EA),
    onPrimary = Color(0xFF2D1D50),
    primaryContainer = Color(0xFF47386B),
    onPrimaryContainer = Color(0xFFEBE3FA),
    secondary = Color(0xFFE3ACBE),
    onSecondary = Color(0xFF481F2E),
    secondaryContainer = Color(0xFF5E3343),
    onSecondaryContainer = Color(0xFFF8DFE8),
    tertiary = Color(0xFF9EC6D4),
    onTertiary = Color(0xFF133440),
    tertiaryContainer = Color(0xFF274854),
    onTertiaryContainer = Color(0xFFD9ECF3),
    background = Color(0xFF18151F),
    onBackground = Color(0xFFF2ECF9),
    surface = Color(0xFF221E2B),
    onSurface = Color(0xFFF2ECF9),
    surfaceVariant = Color(0xFF2E293A),
    onSurfaceVariant = Color(0xFFBFB6CF),
    outline = Color(0xFF4A425B),
    outlineVariant = Color(0xFF383246),
    error = Color(0xFFF29BA8),
    onError = Color(0xFF561520),
    errorContainer = Color(0xFF5B222C),
    onErrorContainer = Color(0xFFFFDADF),
)

// Palette 4 : "Sable chaud" — lin naturel, ocre doux et bois flotté
private val SableChaudLightColors = lightColorScheme(
    primary = Color(0xFF966B3C),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFF4E5CE),
    onPrimaryContainer = Color(0xFF422A10),
    secondary = Color(0xFF6B7C64),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFE4EBDF),
    onSecondaryContainer = Color(0xFF273421),
    tertiary = Color(0xFFB4735B),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFF6E2DA),
    onTertiaryContainer = Color(0xFF4C2416),
    background = Color(0xFFFBF8F1),
    onBackground = Color(0xFF322A21),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF322A21),
    surfaceVariant = Color(0xFFF2ECE0),
    onSurfaceVariant = Color(0xFF6B6051),
    outline = Color(0xFFE0D5C3),
    outlineVariant = Color(0xFFEDE5D6),
    error = Color(0xFFC35852),
    onError = Color.White,
    errorContainer = Color(0xFFFCE4E2),
    onErrorContainer = Color(0xFF591B17),
)

private val SableChaudDarkColors = darkColorScheme(
    primary = Color(0xFFDFBA89),
    onPrimary = Color(0xFF3C260C),
    primaryContainer = Color(0xFF593E1F),
    onPrimaryContainer = Color(0xFFF7E6CD),
    secondary = Color(0xFFB0C1A7),
    onSecondary = Color(0xFF21301C),
    secondaryContainer = Color(0xFF364630),
    onSecondaryContainer = Color(0xFFE1EBDC),
    tertiary = Color(0xFFE5AE9A),
    onTertiary = Color(0xFF441F12),
    tertiaryContainer = Color(0xFF5E3224),
    onTertiaryContainer = Color(0xFFF8E0D7),
    background = Color(0xFF1B1814),
    onBackground = Color(0xFFF4EFE6),
    surface = Color(0xFF25211B),
    onSurface = Color(0xFFF4EFE6),
    surfaceVariant = Color(0xFF332D25),
    onSurfaceVariant = Color(0xFFC4BAAB),
    outline = Color(0xFF4F473B),
    outlineVariant = Color(0xFF3D362D),
    error = Color(0xFFF29B96),
    onError = Color(0xFF561512),
    errorContainer = Color(0xFF5B2320),
    onErrorContainer = Color(0xFFFFDBD8),
)

data class PalettePreviewColors(
    val background: Color,
    val surfaceVariant: Color,
    val primary: Color,
    val secondary: Color,
    val tertiary: Color,
    val onBackground: Color,
)

fun colorSchemeFor(
    palette: AppColorPalette,
    darkTheme: Boolean,
): ColorScheme = when (palette) {
    AppColorPalette.AUBE_PECHE -> if (darkTheme) AubePecheDarkColors else AubePecheLightColors
    AppColorPalette.SAUGE_FORET -> if (darkTheme) SaugeForetDarkColors else SaugeForetLightColors
    AppColorPalette.LAVANDE_SOIR -> if (darkTheme) LavandeSoirDarkColors else LavandeSoirLightColors
    AppColorPalette.SABLE_CHAUD -> if (darkTheme) SableChaudDarkColors else SableChaudLightColors
}

fun palettePreviewColors(
    palette: AppColorPalette,
    darkTheme: Boolean,
): PalettePreviewColors {
    val scheme = colorSchemeFor(palette, darkTheme)
    return PalettePreviewColors(
        background = scheme.background,
        surfaceVariant = scheme.surfaceVariant,
        primary = scheme.primary,
        secondary = scheme.secondary,
        tertiary = scheme.tertiary,
        onBackground = scheme.onBackground,
    )
}

private val PetitMatinTypography = Typography(
    displayLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 48.sp,
        lineHeight = 56.sp,
        letterSpacing = (-0.5).sp,
    ),
    headlineLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 28.sp,
        lineHeight = 36.sp,
    ),
    headlineMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 22.sp,
        lineHeight = 28.sp,
    ),
    titleLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 19.sp,
        lineHeight = 25.sp,
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 22.sp,
    ),
    bodyLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 22.sp,
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp,
    ),
    labelLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = 20.sp,
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp,
    ),
)

private val PetitMatinShapes = Shapes(
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(26.dp),
    extraLarge = RoundedCornerShape(32.dp),
)

val LocalColorPalette = staticCompositionLocalOf { AppColorPalette.AUBE_PECHE }

@Composable
fun PetitMatinTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    colorPalette: AppColorPalette = AppColorPalette.AUBE_PECHE,
    content: @Composable () -> Unit,
) {
    val darkTheme = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }

    CompositionLocalProvider(LocalColorPalette provides colorPalette) {
        MaterialTheme(
            colorScheme = colorSchemeFor(colorPalette, darkTheme),
            typography = PetitMatinTypography,
            shapes = PetitMatinShapes,
            content = content,
        )
    }
}
