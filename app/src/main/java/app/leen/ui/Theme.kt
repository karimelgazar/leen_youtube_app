package app.leen.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import app.leen.R

object LeenColors {
    val Dusk = Color(0xFF0F4450)
    val Lagoon = Color(0xFF2C8C99)
    val Mist = Color(0xFFE9F4F5)
    val Sun = Color(0xFFFFC94D)
    val Coral = Color(0xFFEE5F4B)
    val Leaf = Color(0xFF4FA66A)
    val Palm = Color(0xFF1F6650)
}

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

private val colors = lightColorScheme(
    primary = LeenColors.Dusk,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFCDE8EB),
    onPrimaryContainer = LeenColors.Dusk,
    secondary = LeenColors.Lagoon,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFCDE8EB),
    onSecondaryContainer = LeenColors.Dusk,
    tertiary = LeenColors.Coral,
    error = Color(0xFFB3261E),
    background = LeenColors.Mist,
    onBackground = Color(0xFF12323A),
    surface = Color.White,
    onSurface = Color(0xFF12323A),
    surfaceVariant = Color(0xFFDCECEE),
    onSurfaceVariant = Color(0xFF456068),
    surfaceContainerHigh = Color.White,
    surfaceContainerHighest = Color(0xFFDCECEE),
    outline = Color(0xFF7C979E),
    outlineVariant = Color(0xFFC4D9DC),
)

@Composable
fun LeenTheme(content: @Composable () -> Unit) =
    MaterialTheme(colorScheme = colors, typography = typography, content = content)
