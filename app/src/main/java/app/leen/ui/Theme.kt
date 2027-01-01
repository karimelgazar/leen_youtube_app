package app.leen.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import app.leen.R
import app.leen.data.ThemeMode

/** Taken from the app icon. These stay the same in both themes. */
object LeenColors {
    val Star = Color(0xFFFFCF24)
    val Heart = Color(0xFFFF5D68)
    val Grape = Color(0xFF6F3CC9)
    val Night = Color(0xFF1B1036)
}

/** For drawings that are not made of theme colours, such as the sky. */
val LocalIsDark = staticCompositionLocalOf { false }

/** Baloo Bhaijaan covers Latin and Arabic, so video titles match the app in both. */
@OptIn(ExperimentalTextApi::class)
private fun baloo(weight: Int) = Font(
    R.font.baloo_bhaijaan,
    FontWeight(weight),
    variationSettings = FontVariation.Settings(FontVariation.weight(weight)),
)

private val Baloo = FontFamily(baloo(400), baloo(500), baloo(600), baloo(700), baloo(800))

private fun style(size: Int, line: Int, weight: FontWeight) =
    TextStyle(fontFamily = Baloo, fontSize = size.sp, lineHeight = line.sp, fontWeight = weight)

private val typography = Typography(
    displayLarge = style(52, 58, FontWeight.ExtraBold),
    displayMedium = style(44, 50, FontWeight.ExtraBold),
    displaySmall = style(36, 42, FontWeight.Bold),
    headlineLarge = style(32, 38, FontWeight.Bold),
    headlineMedium = style(28, 34, FontWeight.Bold),
    headlineSmall = style(24, 30, FontWeight.Bold),
    titleLarge = style(21, 27, FontWeight.Bold),
    titleMedium = style(18, 24, FontWeight.SemiBold),
    titleSmall = style(16, 21, FontWeight.SemiBold),
    bodyLarge = style(18, 26, FontWeight.Normal),
    bodyMedium = style(16, 23, FontWeight.Normal),
    bodySmall = style(14, 20, FontWeight.Normal),
    labelLarge = style(17, 22, FontWeight.Bold),
    labelMedium = style(14, 19, FontWeight.SemiBold),
    labelSmall = style(13, 17, FontWeight.SemiBold),
)

private val lightColors = lightColorScheme(
    primary = LeenColors.Grape,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE6DAFC),
    onPrimaryContainer = Color(0xFF2E1068),
    secondary = Color(0xFF0B77B7),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFD5EBFB),
    onSecondaryContainer = Color(0xFF06324F),
    tertiary = LeenColors.Heart,
    error = Color(0xFFB3261E),
    background = Color(0xFFF4F6FF),
    onBackground = Color(0xFF211A38),
    surface = Color.White,
    onSurface = Color(0xFF211A38),
    surfaceVariant = Color(0xFFE4E6F6),
    onSurfaceVariant = Color(0xFF5A5573),
    surfaceContainer = Color.White,
    surfaceContainerHigh = Color.White,
    surfaceContainerHighest = Color(0xFFE4E6F6),
    outline = Color(0xFF8681A0),
    outlineVariant = Color(0xFFCFCDE3),
)

private val darkColors = darkColorScheme(
    primary = Color(0xFFC9AEFF),
    onPrimary = Color(0xFF2E1068),
    primaryContainer = Color(0xFF4A2A92),
    onPrimaryContainer = Color(0xFFEBDFFF),
    secondary = Color(0xFF8CCBF7),
    onSecondary = Color(0xFF06324F),
    secondaryContainer = Color(0xFF184A69),
    onSecondaryContainer = Color(0xFFD5EBFB),
    tertiary = LeenColors.Heart,
    error = Color(0xFFFFB4AB),
    background = Color(0xFF110E1C),
    onBackground = Color(0xFFF0EDFA),
    surface = Color(0xFF1E1A2E),
    onSurface = Color(0xFFF0EDFA),
    surfaceVariant = Color(0xFF332D48),
    onSurfaceVariant = Color(0xFFBBB5D0),
    surfaceContainer = Color(0xFF272238),
    surfaceContainerHigh = Color(0xFF272238),
    surfaceContainerHighest = Color(0xFF332D48),
    outline = Color(0xFF8F88A8),
    outlineVariant = Color(0xFF463F5E),
)

@Composable
fun LeenTheme(mode: ThemeMode, content: @Composable () -> Unit) {
    val dark = mode == ThemeMode.DARK
    CompositionLocalProvider(LocalIsDark provides dark) {
        MaterialTheme(if (dark) darkColors else lightColors, typography = typography, content = content)
    }
}
