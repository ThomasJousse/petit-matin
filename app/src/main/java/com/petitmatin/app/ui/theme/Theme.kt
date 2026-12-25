package com.petitmatin.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.petitmatin.app.data.preferences.ThemeMode

// Palette "Aube Douce" — chaleureuse, pastel, mignonne et douce au réveil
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

// Palette sombre "Aube Nuit Douce" — confortable dans la pénombre du matin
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

private val LightColors = lightColorScheme(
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
)

private val DarkColors = darkColorScheme(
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
)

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

@Composable
fun PetitMatinTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    content: @Composable () -> Unit,
) {
    val darkTheme = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }

    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        typography = PetitMatinTypography,
        shapes = PetitMatinShapes,
        content = content,
    )
}
