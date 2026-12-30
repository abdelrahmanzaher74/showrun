package io.github.abdelrahmanzaher74.showrun.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.abdelrahmanzaher74.showrun.R

private val Barlow = FontFamily(
    Font(R.font.barlow_regular, FontWeight.Normal),
    Font(R.font.barlow_medium, FontWeight.Medium),
    Font(R.font.barlow_semibold, FontWeight.SemiBold),
)

/** The narrow letters printed on the front of a router. */
private val Label = FontFamily(
    Font(R.font.barlow_condensed_medium, FontWeight.Medium),
    Font(R.font.barlow_condensed_semibold, FontWeight.SemiBold),
    Font(R.font.barlow_condensed_bold, FontWeight.Bold),
)

private val Mono = FontFamily(Font(R.font.plex_mono_regular, FontWeight.Normal), Font(R.font.plex_mono_medium, FontWeight.Medium))

/** Colours of the equipment itself and of the findings, next to the Material ones. */
@Immutable
data class Panel(
    val plate: Color,
    val plateEdge: Color,
    val plateText: Color,
    val plateSoft: Color,
    val high: Color,
    val medium: Color,
    val low: Color,
    val added: Color,
    val addedGround: Color,
    val removed: Color,
    val removedGround: Color,
    val field: Color,
    val ledUp: Color = Color(0xFF5BE59A),
    val ledDown: Color = Color(0xFFFFB52E),
    val cable: Color = Color(0xFF3B8AF2),
    val cableClip: Color = Color(0xFF1C5FBF),
    val socket: Color = Color(0xFF0D1419),
    val tag: Color = Color(0xFFF5C518),
)

private val LightPanel = Panel(
    plate = Color(0xFF26323B), plateEdge = Color(0xFF3D4C57), plateText = Color(0xFFEDF3F6), plateSoft = Color(0xFFAEBCC6),
    high = Color(0xFFB42318), medium = Color(0xFF8A5200), low = Color(0xFF3F5563),
    added = Color(0xFF0F4C9A), addedGround = Color(0xFFDCE9FB), removed = Color(0xFF8A3B00), removedGround = Color(0xFFFBE4D2),
    field = Color.White,
)

private val DarkPanel = Panel(
    plate = Color(0xFF2E3C46), plateEdge = Color(0xFF4B5C68), plateText = Color(0xFFF2F6F8), plateSoft = Color(0xFFB9C6CE),
    high = Color(0xFFFFB4A9), medium = Color(0xFFFFD08A), low = Color(0xFFB7C7D2),
    added = Color(0xFFA9CBFF), addedGround = Color(0xFF16304F), removed = Color(0xFFFFBE94), removedGround = Color(0xFF4A2710),
    field = Color(0xFF10171C),
)

private val LightColors = lightColorScheme(
    primary = Color(0xFF1857B8), onPrimary = Color.White, primaryContainer = Color(0xFFDCE7F8), onPrimaryContainer = Color(0xFF17212A),
    secondary = Color(0xFF4A5963), background = Color(0xFFE4E9ED), onBackground = Color(0xFF17212A),
    surface = Color(0xFFE4E9ED), onSurface = Color(0xFF17212A), onSurfaceVariant = Color(0xFF4A5963),
    surfaceContainerLowest = Color.White, surfaceContainerLow = Color(0xFFF7F9FA), surfaceContainer = Color(0xFFF7F9FA),
    surfaceContainerHigh = Color(0xFFF7F9FA), surfaceContainerHighest = Color(0xFFD8E0E6),
    outline = Color(0xFF6B7C87), outlineVariant = Color(0xFFC6D0D7), error = Color(0xFFB42318),
    inverseSurface = Color(0xFF26323B), inverseOnSurface = Color(0xFFEDF3F6), inversePrimary = Color(0xFF9CC1FF),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF9CC1FF), onPrimary = Color(0xFF0A2A5C), primaryContainer = Color(0xFF1F3553), onPrimaryContainer = Color(0xFFE6EDF1),
    secondary = Color(0xFFA9B8C2), background = Color(0xFF10171C), onBackground = Color(0xFFE6EDF1),
    surface = Color(0xFF10171C), onSurface = Color(0xFFE6EDF1), onSurfaceVariant = Color(0xFFA9B8C2),
    surfaceContainerLowest = Color(0xFF0B1115), surfaceContainerLow = Color(0xFF1B252C), surfaceContainer = Color(0xFF1B252C),
    surfaceContainerHigh = Color(0xFF1B252C), surfaceContainerHighest = Color(0xFF2B3942),
    outline = Color(0xFF7F909B), outlineVariant = Color(0xFF33424D), error = Color(0xFFFFB4A9),
    inverseSurface = Color(0xFFE6EDF1), inverseOnSurface = Color(0xFF17212A), inversePrimary = Color(0xFF1857B8),
)

private fun text(size: Int, line: Int, weight: FontWeight = FontWeight.Normal, family: FontFamily = Barlow) =
    TextStyle(fontFamily = family, fontWeight = weight, fontSize = size.sp, lineHeight = line.sp)

private val Type = Typography(
    headlineLarge = text(32, 37, FontWeight.SemiBold),
    titleLarge = text(22, 27, FontWeight.SemiBold),
    titleMedium = text(17, 23, FontWeight.SemiBold),
    titleSmall = text(16, 21, FontWeight.SemiBold),
    bodyLarge = text(17, 25),
    bodyMedium = text(15, 21),
    bodySmall = text(14, 19),
    labelLarge = text(17, 22, FontWeight.SemiBold),
    labelMedium = text(15, 18, FontWeight.SemiBold, Label),
    labelSmall = text(14, 18, FontWeight.Medium, Label),
)

/** Text that is not part of the Material set: names on the faceplate, and anything copied from the command line. */
object ShowRunType {
    val plateName = text(27, 28, FontWeight.Bold, Label)
    val plateNameBig = text(34, 35, FontWeight.Bold, Label)
    val portName = text(17, 21, FontWeight.SemiBold, Label)
    val tag = text(13, 18, FontWeight.Bold, Label)
    val command = text(14, 21, family = Mono)
    val commandSmall = text(13, 19, family = Mono)
    val commandStrong = text(14, 20, FontWeight.Medium, Mono)
    val fingerprint = text(18, 26, FontWeight.Medium, Mono)
}

private val LocalPanel = staticCompositionLocalOf { LightPanel }

val MaterialTheme.panel: Panel
    @Composable get() = LocalPanel.current

@Composable
fun ShowRunTheme(dark: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalPanel provides if (dark) DarkPanel else LightPanel) {
        MaterialTheme(
            colorScheme = if (dark) DarkColors else LightColors,
            typography = Type,
            shapes = Shapes(small = RoundedCornerShape(6.dp), medium = RoundedCornerShape(4.dp), large = RoundedCornerShape(8.dp)),
        ) {
            CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onBackground, content = content)
        }
    }
}
