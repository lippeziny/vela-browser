// language: Kotlin, file: Theme.kt
package app.vela.browser.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

// Provisional Vela identity (no reference image was attached to the spec).
val Ink = Color(0xFF0B1020)
val InkDeep = Color(0xFF070B16)
val Surface1 = Color(0xFF111A2E)
val Surface2 = Color(0xFF16233D)
val Surface3 = Color(0xFF1C2C4B)
val Teal = Color(0xFF5EEAD4)
val TealDeep = Color(0xFF2DD4BF)
val Amber = Color(0xFFF5B95F)
val Coral = Color(0xFFF87171)
val Violet = Color(0xFFA5B4FC)
val TextPrimary = Color(0xFFF4F7FB)
val TextSecondary = Color(0xFF9FB0C9)
val OutlineDark = Color(0xFF243352)

val Paper = Color(0xFFF6F1E7)
val PaperDeep = Color(0xFFEFE7D8)
val PaperSurface = Color(0xFFFFFDF8)
val InkLight = Color(0xFF1B2233)
val InkLightSecondary = Color(0xFF5C6678)
val PaperOutline = Color(0xFFE1D8C8)
val TealLight = Color(0xFF0F766E)
val AmberLight = Color(0xFFB45309)

private val DarkColors = darkColorScheme(
    primary = Teal,
    onPrimary = Ink,
    primaryContainer = Color(0xFF123B3A),
    onPrimaryContainer = Teal,
    secondary = Amber,
    onSecondary = Ink,
    secondaryContainer = Color(0xFF3B2A12),
    onSecondaryContainer = Amber,
    tertiary = Violet,
    background = Ink,
    onBackground = TextPrimary,
    surface = Surface1,
    onSurface = TextPrimary,
    surfaceVariant = Surface2,
    onSurfaceVariant = TextSecondary,
    outline = OutlineDark,
    error = Coral,
    onError = Ink,
    surfaceContainer = Surface1,
    surfaceContainerHigh = Surface2,
    surfaceContainerHighest = Surface3,
    surfaceContainerLow = InkDeep
)

private val LightColors = lightColorScheme(
    primary = TealLight,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFCBEEE8),
    onPrimaryContainer = Color(0xFF00373A),
    secondary = AmberLight,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFFCE6C4),
    onSecondaryContainer = Color(0xFF3B2400),
    tertiary = Color(0xFF4F46E5),
    background = Paper,
    onBackground = InkLight,
    surface = PaperSurface,
    onSurface = InkLight,
    surfaceVariant = PaperDeep,
    onSurfaceVariant = InkLightSecondary,
    outline = PaperOutline,
    error = Color(0xFFB91C1C),
    onError = Color.White,
    surfaceContainer = PaperSurface,
    surfaceContainerHigh = PaperDeep,
    surfaceContainerHighest = Color(0xFFE8DFCE),
    surfaceContainerLow = Paper
)

private val VelaTypography = Typography(
    displaySmall = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Bold, fontSize = 32.sp, letterSpacing = (-0.5).sp),
    headlineMedium = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Bold, fontSize = 26.sp),
    headlineSmall = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.SemiBold, fontSize = 21.sp),
    titleLarge = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.SemiBold, fontSize = 18.sp),
    titleMedium = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.SemiBold, fontSize = 15.sp),
    titleSmall = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Medium, fontSize = 13.sp),
    bodyLarge = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Normal, fontSize = 15.sp, lineHeight = 22.sp),
    bodyMedium = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Normal, fontSize = 13.5.sp, lineHeight = 20.sp),
    bodySmall = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Normal, fontSize = 12.sp, lineHeight = 17.sp),
    labelLarge = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.SemiBold, fontSize = 13.sp),
    labelMedium = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Medium, fontSize = 11.5.sp, letterSpacing = 0.2.sp),
    labelSmall = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Medium, fontSize = 10.5.sp)
)

@Composable
fun VelaTheme(themeMode: String, content: @Composable () -> Unit) {
    val dark = when (themeMode) {
        "light" -> false
        "dark" -> true
        else -> androidx.compose.foundation.isSystemInDarkTheme()
    }
    MaterialTheme(
        colorScheme = if (dark) DarkColors else LightColors,
        typography = VelaTypography,
        content = content
    )
}
