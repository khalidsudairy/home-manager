package app.homemanager.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import app.homemanager.data.settings.Accent

// Design tokens. Source of truth: docs/DESIGN.md (and src/theme/tokens.ts on the web). Keep in sync.

data class AccentValues(val accent: Color, val accentEnd: Color, val accentText: Color, val onAccent: Color)

data class AccentPair(val light: AccentValues, val dark: AccentValues)

object Tokens {
    val accents: Map<Accent, AccentPair> = mapOf(
        Accent.coral to AccentPair(
            AccentValues(Color(0xFFF2545B), Color(0xFFDC2F62), Color(0xFFD83A55), Color.White),
            AccentValues(Color(0xFFF2545B), Color(0xFFDC2F62), Color(0xFFFF6F83), Color.White),
        ),
        Accent.tangerine to AccentPair(
            AccentValues(Color(0xFFEE6C1F), Color(0xFFC94A10), Color(0xFFB9470C), Color.White),
            AccentValues(Color(0xFFF07A2E), Color(0xFFCC5216), Color(0xFFFF9A57), Color.White),
        ),
        Accent.green to AccentPair(
            AccentValues(Color(0xFF2C9A5A), Color(0xFF1D7745), Color(0xFF1C7A45), Color.White),
            AccentValues(Color(0xFF2FA562), Color(0xFF1F7F49), Color(0xFF57D08A), Color.White),
        ),
        Accent.teal to AccentPair(
            AccentValues(Color(0xFF0F9585), Color(0xFF0A6F66), Color(0xFF0B7C70), Color.White),
            AccentValues(Color(0xFF12A08F), Color(0xFF0B776C), Color(0xFF3CCDB8), Color.White),
        ),
        Accent.ocean to AccentPair(
            AccentValues(Color(0xFF2F7CEB), Color(0xFF1C5BCB), Color(0xFF1F62D1), Color.White),
            AccentValues(Color(0xFF3B86F0), Color(0xFF2164D6), Color(0xFF78AAFF), Color.White),
        ),
        Accent.indigo to AccentPair(
            AccentValues(Color(0xFF5A5CF0), Color(0xFF4136C9), Color(0xFF4A45DC), Color.White),
            AccentValues(Color(0xFF6466F3), Color(0xFF4A3FD6), Color(0xFF9FA1FF), Color.White),
        ),
        Accent.plum to AccentPair(
            AccentValues(Color(0xFFA14FCF), Color(0xFF7B2FA6), Color(0xFF8A39B8), Color.White),
            AccentValues(Color(0xFFA85AD6), Color(0xFF8236AE), Color(0xFFCB8CF0), Color.White),
        ),
        Accent.graphite to AccentPair(
            AccentValues(Color(0xFF3D3D3D), Color(0xFF1A1A1A), Color(0xFF222222), Color.White),
            AccentValues(Color(0xFFEDEDED), Color(0xFFBDBDBD), Color(0xFFF5F5F5), Color(0xFF121212)),
        ),
    )

    fun accent(accent: Accent, dark: Boolean): AccentValues {
        val pair = accents[accent] ?: accents.getValue(Accent.coral)
        return if (dark) pair.dark else pair.light
    }

    /** Soft "photo" gradients used where a real photo is missing (avatars, cards). */
    val photoGradients: List<Pair<Color, Color>> = listOf(
        Color(0xFFA3C6E3) to Color(0xFF3A6890),
        Color(0xFFE2D3BF) to Color(0xFF8A735C),
        Color(0xFFB9D7B0) to Color(0xFF4F7A47),
        Color(0xFFE7C2C8) to Color(0xFF9A5662),
        Color(0xFFCFC6E8) to Color(0xFF5E5490),
        Color(0xFFE9D7A8) to Color(0xFF9A7A2E),
        Color(0xFFBFD9D6) to Color(0xFF3E7570),
        Color(0xFFD9CFC6) to Color(0xFF6E6258),
    )

    fun gradient(hue: Int): Pair<Color, Color> = photoGradients[Math.floorMod(hue, photoGradients.size)]
}

/** Neutrals and status colors for one mode (docs/DESIGN.md "Neutrals" and "Status colors"). */
data class HomeColors(
    val bg: Color,
    val ink: Color,
    val muted: Color,
    val line: Color,
    val lineStrong: Color,
    val soft: Color,
    val shadow: Color,
    val badge: Color,
    val badgeInk: Color,
    val danger: Color,
    val dangerSoft: Color,
    val warning: Color,
    val warningSoft: Color,
    val success: Color,
    val successSoft: Color,
    val accent: Color,
    val accentEnd: Color,
    val accentText: Color,
    val onAccent: Color,
    val isDark: Boolean,
)

object Neutrals {
    fun of(dark: Boolean, a: AccentValues): HomeColors = if (!dark) {
        HomeColors(
            bg = Color(0xFFFFFFFF), ink = Color(0xFF222222), muted = Color(0xFF6A6A6A), line = Color(0xFFEBEBEB),
            lineStrong = Color(0xFFDDDDDD), soft = Color(0xFFF4F4F4), shadow = Color(0x1F000000),
            badge = Color.White, badgeInk = Color(0xFF222222),
            danger = Color(0xFFC62F2F), dangerSoft = Color(0xFFFDE8E8),
            warning = Color(0xFF9A5800), warningSoft = Color(0xFFFDF0DC),
            success = Color(0xFF1E7B45), successSoft = Color(0xFFE3F4EA),
            accent = a.accent, accentEnd = a.accentEnd, accentText = a.accentText, onAccent = a.onAccent, isDark = false,
        )
    } else {
        HomeColors(
            bg = Color(0xFF121212), ink = Color(0xFFF5F5F5), muted = Color(0xFFA3A3A3), line = Color(0xFF262626),
            lineStrong = Color(0xFF3A3A3A), soft = Color(0xFF1F1F1F), shadow = Color(0x8C000000),
            badge = Color.White, badgeInk = Color(0xFF222222),
            danger = Color(0xFFFF7A7A), dangerSoft = Color(0xFF3A1C1C),
            warning = Color(0xFFF2B24C), warningSoft = Color(0xFF3A2C14),
            success = Color(0xFF4CC38A), successSoft = Color(0xFF173226),
            accent = a.accent, accentEnd = a.accentEnd, accentText = a.accentText, onAccent = a.onAccent, isDark = true,
        )
    }
}

/** docs/DESIGN.md "Shape and spacing". */
object Radius {
    val photo = 14.dp
    val card = 14.dp
    val tile = 12.dp
    val button = 10.dp
    val sheet = 24.dp
}

object Space {
    val xs = 4.dp
    val sm = 8.dp
    val md = 12.dp
    val lg = 16.dp
    val xl = 20.dp
    val xxl = 24.dp
    val screen = 20.dp
}
