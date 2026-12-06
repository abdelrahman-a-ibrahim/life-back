package app.lifeback.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

val Bg = Color(0xFF121417)
val Card = Color(0xFF1B1E23)
val Line = Color(0xFF2A2E35)
val Ink = Color(0xFFEEF0F3)
val Mute = Color(0xFF9AA2AE)
val Coral = Color(0xFFFF4F3A)
val Teal = Color(0xFF2DD4BF)
val CellPast = Color(0xFF3A3F48)
val CellFuture = Color(0xFF23272E)

private val colors = darkColorScheme(
    primary = Coral,
    onPrimary = Color.White,
    secondary = Teal,
    background = Bg,
    onBackground = Ink,
    surface = Bg,
    onSurface = Ink,
    surfaceVariant = Card,
    onSurfaceVariant = Mute,
    outline = Line,
)

private val type = Typography(
    displayLarge = TextStyle(fontSize = 72.sp, lineHeight = 74.sp, fontWeight = FontWeight.Black),
    headlineLarge = TextStyle(fontSize = 34.sp, lineHeight = 38.sp, fontWeight = FontWeight.Bold),
    headlineSmall = TextStyle(fontSize = 22.sp, lineHeight = 28.sp, fontWeight = FontWeight.Bold),
    titleLarge = TextStyle(fontSize = 26.sp, lineHeight = 30.sp, fontWeight = FontWeight.Bold),
    bodyLarge = TextStyle(fontSize = 17.sp, lineHeight = 25.sp),
    bodyMedium = TextStyle(fontSize = 15.sp, lineHeight = 22.sp),
    labelMedium = TextStyle(fontSize = 13.sp, lineHeight = 18.sp, fontWeight = FontWeight.Medium),
)

@Composable
fun LifeBackTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = colors, typography = type, content = content)
}
