package app.clearsms.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/**
 * One section's accent.
 *
 * @property accent buttons, selected pills, links.
 * @property onAccent text on [accent].
 * @property tint quiet fill: outgoing bubbles, summary cards.
 * @property strongTint selected rows and badges; must differ from [tint].
 */
internal data class SectionAccent(
    val accent: Color,
    val onAccent: Color,
    val tint: Color,
    val strongTint: Color,
)

/** The app's areas. Neutrals are shared; only the accent changes. */
enum class AppSection(
    internal val light: SectionAccent,
    internal val dark: SectionAccent,
) {
    INBOX(
        light = SectionAccent(Color(0xFF2F5BE0), Color.White, Color(0xFFE4EBFD), Color(0xFFC9D7FB)),
        dark = SectionAccent(Color(0xFF7EA2FF), Color(0xFF050506), Color(0xFF131D3B), Color(0xFF223160)),
    ),
    FINANCE(
        light = SectionAccent(Color(0xFFA55608), Color.White, Color(0xFFFDEECB), Color(0xFFF9DC9B)),
        dark = SectionAccent(Color(0xFFFBAB2C), Color(0xFF050506), Color(0xFF31210A), Color(0xFF4F3610)),
    ),
    ALERTS(
        light = SectionAccent(Color(0xFF9D33CF), Color.White, Color(0xFFF6E6FB), Color(0xFFEACBF5)),
        dark = SectionAccent(Color(0xFFD694FF), Color(0xFF050506), Color(0xFF2C1838), Color(0xFF47275A)),
    ),
    SETTINGS(
        light = SectionAccent(Color(0xFF475569), Color.White, Color(0xFFE7EAEF), Color(0xFFCFD6E0)),
        dark = SectionAccent(Color(0xFF94A3B8), Color(0xFF050506), Color(0xFF1B1F27), Color(0xFF2E3543)),
    ),
}

/** The built-in palette for [section], used unless wallpaper colours are on. */
internal fun sectionColorScheme(
    section: AppSection,
    dark: Boolean,
): ColorScheme = if (dark) darkScheme(section.dark) else lightScheme(section.light)

private fun lightScheme(section: SectionAccent): ColorScheme {
    val ink = Color(0xFF0C0C0F)
    return lightColorScheme(
        primary = section.accent,
        onPrimary = section.onAccent,
        primaryContainer = section.tint,
        onPrimaryContainer = ink,
        inversePrimary = section.strongTint,
        secondary = Color(0xFF5C5C68),
        onSecondary = Color.White,
        secondaryContainer = section.strongTint,
        onSecondaryContainer = ink,
        tertiary = Color(0xFF1F6F3A),
        onTertiary = Color.White,
        tertiaryContainer = Color(0xFFDFF3E1),
        onTertiaryContainer = Color(0xFF0F3D1E),
        background = Color(0xFFFAFAFA),
        onBackground = ink,
        surface = Color(0xFFFAFAFA),
        onSurface = ink,
        surfaceVariant = Color(0xFFECECF0),
        onSurfaceVariant = Color(0xFF5C5C68),
        surfaceTint = section.accent,
        inverseSurface = Color(0xFF26262C),
        inverseOnSurface = Color(0xFFFAFAFA),
        error = Color(0xFFB3261E),
        onError = Color.White,
        errorContainer = Color(0xFFFDE5E3),
        onErrorContainer = Color(0xFF7A1712),
        outline = Color(0xFF7C7C88),
        outlineVariant = Color(0xFFE2E2E5),
        surfaceBright = Color.White,
        surfaceDim = Color(0xFFE4E4E9),
        surfaceContainerLowest = Color.White,
        surfaceContainerLow = Color.White,
        surfaceContainer = Color.White,
        surfaceContainerHigh = Color(0xFFF3F3F6),
        surfaceContainerHighest = Color(0xFFECECF0),
    )
}

private fun darkScheme(section: SectionAccent): ColorScheme {
    val paper = Color(0xFFFAFAFA)
    return darkColorScheme(
        primary = section.accent,
        onPrimary = section.onAccent,
        primaryContainer = section.tint,
        onPrimaryContainer = paper,
        inversePrimary = section.strongTint,
        secondary = Color(0xFFA3A3AD),
        onSecondary = Color(0xFF050506),
        secondaryContainer = section.strongTint,
        onSecondaryContainer = paper,
        tertiary = Color(0xFF86D69B),
        onTertiary = Color(0xFF050506),
        tertiaryContainer = Color(0xFF10301A),
        onTertiaryContainer = Color(0xFFBCF0C6),
        background = Color(0xFF050506),
        onBackground = paper,
        surface = Color(0xFF050506),
        onSurface = paper,
        surfaceVariant = Color(0xFF1B1B20),
        onSurfaceVariant = Color(0xFFA3A3AD),
        surfaceTint = section.accent,
        inverseSurface = Color(0xFFECECF0),
        inverseOnSurface = Color(0xFF0C0C0F),
        error = Color(0xFFFFB4AB),
        onError = Color(0xFF050506),
        errorContainer = Color(0xFF3A1512),
        onErrorContainer = Color(0xFFFFDAD6),
        outline = Color(0xFF7C7C88),
        outlineVariant = Color(0xFF26262B),
        surfaceBright = Color(0xFF26262C),
        surfaceDim = Color(0xFF050506),
        surfaceContainerLowest = Color(0xFF050506),
        surfaceContainerLow = Color(0xFF121216),
        surfaceContainer = Color(0xFF17171B),
        surfaceContainerHigh = Color(0xFF17171B),
        surfaceContainerHighest = Color(0xFF1B1B20),
    )
}

/** Whether the built-in palette is dark; null while wallpaper colours are in use. */
internal val LocalBuiltInPaletteDark = staticCompositionLocalOf<Boolean?> { null }

/** Switches the accent to [section]. Wallpaper colours, when on, stay as they are. */
@Composable
fun SectionTheme(
    section: AppSection,
    content: @Composable () -> Unit,
) {
    val dark = LocalBuiltInPaletteDark.current
    MaterialTheme(
        colorScheme = if (dark == null) MaterialTheme.colorScheme else remember(section, dark) { sectionColorScheme(section, dark) },
        typography = MaterialTheme.typography,
        shapes = MaterialTheme.shapes,
        content = content,
    )
}
