package app.homemanager.ui.theme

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
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.homemanager.data.settings.Accent
import app.homemanager.data.settings.ModePref

val LocalHomeColors = staticCompositionLocalOf { Neutrals.of(false, Tokens.accent(Accent.coral, false)) }

/** Design colors that Material's scheme doesn't have (status colors, accent gradient, neutrals). */
object HomeTheme {
    val colors: HomeColors
        @Composable get() = LocalHomeColors.current
}

fun isDark(mode: ModePref, systemDark: Boolean): Boolean = when (mode) {
    ModePref.system -> systemDark
    ModePref.light -> false
    ModePref.dark -> true
}

/**
 * The app theme: one of the 8 accents (or Android 12+ dynamic color) in light or dark.
 * [dynamicScheme] returns the wallpaper-based scheme, or null where it isn't available.
 */
@Composable
fun HomeManagerTheme(
    accent: Accent,
    mode: ModePref,
    dynamicScheme: (dark: Boolean) -> ColorScheme?,
    content: @Composable () -> Unit,
) {
    val dark = isDark(mode, isSystemInDarkTheme())
    val dynamic = if (accent == Accent.dynamic) dynamicScheme(dark) else null
    val accentValues = if (dynamic != null) {
        AccentValues(
            accent = dynamic.primary,
            accentEnd = lerp(dynamic.primary, Color.Black, 0.18f),
            accentText = dynamic.primary,
            onAccent = dynamic.onPrimary,
        )
    } else {
        Tokens.accent(if (accent == Accent.dynamic) Accent.coral else accent, dark)
    }
    val home = Neutrals.of(dark, accentValues)
    val scheme = dynamic ?: designScheme(home)
    MaterialTheme(colorScheme = scheme, typography = AppTypography, shapes = AppShapes) {
        CompositionLocalProvider(LocalHomeColors provides home, content = content)
    }
}

private fun onColorFor(c: Color): Color = if (c.luminance() > 0.45f) Color(0xFF121212) else Color.White

/** Maps the DESIGN.md tokens onto a Material 3 color scheme. Everything but the accent stays neutral. */
fun designScheme(n: HomeColors): ColorScheme {
    val primary = n.accentText
    val tint = lerp(n.bg, n.accent, if (n.isDark) 0.22f else 0.12f)
    return if (!n.isDark) {
        lightColorScheme(
            primary = primary, onPrimary = onColorFor(primary),
            primaryContainer = tint, onPrimaryContainer = n.accentText,
            inversePrimary = n.accent,
            secondary = primary, onSecondary = onColorFor(primary),
            secondaryContainer = tint, onSecondaryContainer = n.accentText,
            tertiary = n.success, onTertiary = Color.White,
            tertiaryContainer = n.successSoft, onTertiaryContainer = n.success,
            background = n.bg, onBackground = n.ink,
            surface = n.bg, onSurface = n.ink,
            surfaceVariant = n.soft, onSurfaceVariant = n.muted,
            surfaceTint = n.bg,
            inverseSurface = n.ink, inverseOnSurface = n.bg,
            error = n.danger, onError = Color.White,
            errorContainer = n.dangerSoft, onErrorContainer = n.danger,
            outline = n.lineStrong, outlineVariant = n.line,
            scrim = Color.Black,
            surfaceBright = n.bg, surfaceDim = Color(0xFFEDEDED),
            surfaceContainerLowest = Color.White, surfaceContainerLow = Color(0xFFFAFAFA),
            surfaceContainer = Color(0xFFF7F7F7), surfaceContainerHigh = n.soft,
            surfaceContainerHighest = n.line,
        )
    } else {
        darkColorScheme(
            primary = primary, onPrimary = onColorFor(primary),
            primaryContainer = tint, onPrimaryContainer = n.accentText,
            inversePrimary = n.accent,
            secondary = primary, onSecondary = onColorFor(primary),
            secondaryContainer = tint, onSecondaryContainer = n.accentText,
            tertiary = n.success, onTertiary = Color(0xFF121212),
            tertiaryContainer = n.successSoft, onTertiaryContainer = n.success,
            background = n.bg, onBackground = n.ink,
            surface = n.bg, onSurface = n.ink,
            surfaceVariant = n.soft, onSurfaceVariant = n.muted,
            surfaceTint = n.bg,
            inverseSurface = n.ink, inverseOnSurface = n.bg,
            error = n.danger, onError = Color(0xFF121212),
            errorContainer = n.dangerSoft, onErrorContainer = n.danger,
            outline = n.lineStrong, outlineVariant = n.line,
            scrim = Color.Black,
            surfaceBright = Color(0xFF2A2A2A), surfaceDim = n.bg,
            surfaceContainerLowest = Color(0xFF0E0E0E), surfaceContainerLow = Color(0xFF171717),
            surfaceContainer = Color(0xFF1A1A1A), surfaceContainerHigh = n.soft,
            surfaceContainerHighest = n.line,
        )
    }
}

private val base = Typography()

/** docs/DESIGN.md "Typography" on the Material type scale (system font; see README about Figtree). */
val AppTypography = Typography(
    headlineLarge = base.headlineLarge.copy(fontSize = 28.sp, lineHeight = 34.sp, fontWeight = FontWeight.ExtraBold),
    headlineMedium = base.headlineMedium.copy(fontSize = 24.sp, lineHeight = 30.sp, fontWeight = FontWeight.ExtraBold),
    headlineSmall = base.headlineSmall.copy(fontSize = 22.sp, fontWeight = FontWeight.ExtraBold),
    titleLarge = base.titleLarge.copy(fontSize = 18.sp, lineHeight = 24.sp, fontWeight = FontWeight.Bold),
    titleMedium = base.titleMedium.copy(fontSize = 15.sp, lineHeight = 20.sp, fontWeight = FontWeight.Bold),
    titleSmall = base.titleSmall.copy(fontSize = 14.sp, fontWeight = FontWeight.Bold),
    bodyLarge = base.bodyLarge.copy(fontSize = 15.sp, lineHeight = 21.sp),
    bodyMedium = base.bodyMedium.copy(fontSize = 13.5.sp, lineHeight = 19.sp),
    bodySmall = base.bodySmall.copy(fontSize = 12.sp),
    labelLarge = base.labelLarge.copy(fontSize = 15.sp, fontWeight = FontWeight.Bold),
    labelMedium = base.labelMedium.copy(fontSize = 12.sp, fontWeight = FontWeight.SemiBold),
    labelSmall = base.labelSmall.copy(fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold),
)

/** Amounts and dates that line up in columns use tabular figures. */
fun TextStyle.tabular(): TextStyle = copy(fontFeatureSettings = "tnum")

val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(Radius.button),
    medium = RoundedCornerShape(Radius.card),
    large = RoundedCornerShape(Radius.sheet),
    extraLarge = RoundedCornerShape(28.dp),
)
