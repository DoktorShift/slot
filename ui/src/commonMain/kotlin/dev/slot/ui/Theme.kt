package dev.slot.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MotionScheme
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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import dev.slot.core.model.Theme
import dev.slot.ui.res.Res
import dev.slot.ui.res.bricolage_grotesque_600
import dev.slot.ui.res.figtree_400
import dev.slot.ui.res.figtree_500
import dev.slot.ui.res.figtree_600
import org.jetbrains.compose.resources.Font

/** Colours beyond Material's roles. The line is a thread of rope; its tags take the app's own colour. [sheet] is what lists and text lie on. */
@Immutable
data class Extra(val rope: Color, val ropeShade: Color, val good: Color, val goodSoft: Color, val warn: Color, val warnSoft: Color, val sidebar: Color, val hairline: Color, val sheet: Color)

private val LightExtra = Extra(Color(0xFFC49A62), Color(0xFFA67C45), Color(0xFF1F6B4D), Color(0xFFDDEEE4), Color(0xFF8A4B14), Color(0xFFF8E8D6), Color(0xFFE8EEE4), Color(0xFFDAE2D7), Color.White)
private val DarkExtra = Extra(Color(0xFFB08A58), Color(0xFF7E6240), Color(0xFF8FD3A8), Color(0xFF1C3A2D), Color(0xFFF0B97E), Color(0xFF3D2A17), Color(0xFF0B1410), Color(0xFF26352D), Color(0xFF1A2720))

val LocalExtra = staticCompositionLocalOf { LightExtra }
val LocalCalm = staticCompositionLocalOf { false }

private val Light = lightColorScheme(
    primary = Color(0xFF5B21B6), onPrimary = Color.White, primaryContainer = Color(0xFFEDE5FB), onPrimaryContainer = Color(0xFF35107A),
    secondary = Color(0xFF17463A), onSecondary = Color.White, secondaryContainer = Color(0xFFDCE9E1), onSecondaryContainer = Color(0xFF10352B),
    tertiary = Color(0xFF8A5A24), onTertiary = Color.White, tertiaryContainer = Color(0xFFF6E7D2), onTertiaryContainer = Color(0xFF4A2E0E),
    background = Color(0xFFF3F6F0), onBackground = Color(0xFF13211B), surface = Color(0xFFF3F6F0), onSurface = Color(0xFF13211B),
    surfaceVariant = Color(0xFFE6ECE6), onSurfaceVariant = Color(0xFF53635A), outline = Color(0xFF7C8C82), outlineVariant = Color(0xFFD3DCD4),
    surfaceContainerLowest = Color.White, surfaceContainerLow = Color(0xFFEDF2EA), surfaceContainer = Color(0xFFE8EEE5), surfaceContainerHigh = Color(0xFFE1E8DE), surfaceContainerHighest = Color(0xFFDAE2D7),
    error = Color(0xFFA8321F), onError = Color.White, errorContainer = Color(0xFFFBE4DF), onErrorContainer = Color(0xFF5E1509),
    inverseSurface = Color(0xFF1E2D26), inverseOnSurface = Color(0xFFEFF5F0), inversePrimary = Color(0xFFC9B2F7),
)

private val Dark = darkColorScheme(
    primary = Color(0xFFC4AAF8), onPrimary = Color(0xFF2C0B69), primaryContainer = Color(0xFF3C2470), onPrimaryContainer = Color(0xFFE9DEFF),
    secondary = Color(0xFFA9D2BC), onSecondary = Color(0xFF0E3226), secondaryContainer = Color(0xFF1F3B30), onSecondaryContainer = Color(0xFFCDEBDA),
    tertiary = Color(0xFFE9BF8B), onTertiary = Color(0xFF452A08), tertiaryContainer = Color(0xFF4B3417), onTertiaryContainer = Color(0xFFFBE3C4),
    background = Color(0xFF101A15), onBackground = Color(0xFFE6EEE8), surface = Color(0xFF101A15), onSurface = Color(0xFFE6EEE8),
    surfaceVariant = Color(0xFF2A3931), onSurfaceVariant = Color(0xFFA5B5AB), outline = Color(0xFF76877D), outlineVariant = Color(0xFF314239),
    surfaceContainerLowest = Color(0xFF0C1511), surfaceContainerLow = Color(0xFF15211B), surfaceContainer = Color(0xFF19261F), surfaceContainerHigh = Color(0xFF203028), surfaceContainerHighest = Color(0xFF283A31),
    error = Color(0xFFFFB4A5), onError = Color(0xFF611507), errorContainer = Color(0xFF6E2414), onErrorContainer = Color(0xFFFFDAD2),
    inverseSurface = Color(0xFFE6EEE8), inverseOnSurface = Color(0xFF1B2721), inversePrimary = Color(0xFF5B21B6),
)

@Composable
private fun typography(): Typography {
    val display = FontFamily(Font(Res.font.bricolage_grotesque_600, FontWeight.SemiBold))
    val text = FontFamily(Font(Res.font.figtree_400, FontWeight.Normal), Font(Res.font.figtree_500, FontWeight.Medium), Font(Res.font.figtree_600, FontWeight.SemiBold))
    fun head(size: Int, line: Int, track: Double) = TextStyle(fontFamily = display, fontWeight = FontWeight.SemiBold, fontSize = size.sp, lineHeight = line.sp, letterSpacing = track.em)
    fun body(size: Double, line: Int, weight: FontWeight = FontWeight.Normal, track: Double = 0.0) = TextStyle(fontFamily = text, fontWeight = weight, fontSize = size.sp, lineHeight = line.sp, letterSpacing = track.em)
    return Typography(
        displayLarge = head(52, 56, -0.03), displayMedium = head(42, 46, -0.028), displaySmall = head(34, 39, -0.025),
        headlineLarge = head(30, 35, -0.022), headlineMedium = head(26, 31, -0.02), headlineSmall = head(22, 27, -0.016),
        titleLarge = head(19, 25, -0.012), titleMedium = body(16.0, 22, FontWeight.SemiBold), titleSmall = body(14.0, 19, FontWeight.SemiBold),
        bodyLarge = body(16.5, 25), bodyMedium = body(15.0, 22), bodySmall = body(13.0, 18),
        labelLarge = body(15.0, 20, FontWeight.SemiBold), labelMedium = body(13.0, 17, FontWeight.Medium), labelSmall = body(12.0, 15, FontWeight.Medium),
    )
}

private val shapes = Shapes(extraSmall = RoundedCornerShape(8.dp), small = RoundedCornerShape(12.dp), medium = RoundedCornerShape(16.dp), large = RoundedCornerShape(22.dp), extraLarge = RoundedCornerShape(30.dp))

@Composable
fun SlotTheme(theme: Theme, calm: Boolean, content: @Composable () -> Unit) {
    val dark = when (theme) { Theme.System -> isSystemInDarkTheme(); Theme.Light -> false; Theme.Dark -> true }
    CompositionLocalProvider(LocalExtra provides if (dark) DarkExtra else LightExtra, LocalCalm provides calm) {
        MaterialExpressiveTheme(
            colorScheme = if (dark) Dark else Light,
            motionScheme = if (calm) MotionScheme.standard() else MotionScheme.expressive(),
            shapes = shapes, typography = typography(), content = content,
        )
    }
}
