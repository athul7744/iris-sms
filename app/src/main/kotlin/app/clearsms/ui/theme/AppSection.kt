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
 * One section's colours.
 *
 * @property page the screen itself.
 * @property card cards, the bottom bar and incoming bubbles on [page].
 * @property raised icon tiles, idle pills and boxes on a [card].
 * @property quiet secondary text.
 * @property accent buttons, selected pills, links.
 * @property tint quiet accent fill: tags and the code card.
 * @property strongTint selected rows; must differ from [tint].
 */
internal data class SectionColors(
    val page: Color,
    val card: Color,
    val raised: Color,
    val line: Color,
    val ink: Color,
    val quiet: Color,
    val accent: Color,
    val onAccent: Color,
    val tint: Color,
    val strongTint: Color,
)

/**
 * The app's areas, each with its own scheme: teal messages, gold money,
 * violet dates. A fact shown in another area wears its home's colour
 * ([FactTag][app.clearsms.ui.components.FactTag]). Settings shares the inbox's.
 */
enum class AppSection(
    internal val light: SectionColors,
    internal val dark: SectionColors,
) {
    INBOX(
        light =
            SectionColors(
                page = Color(0xFFEEF3F0),
                card = Color(0xFFFFFFFF),
                raised = Color(0xFFE0E9E4),
                line = Color(0xFFD3DDD8),
                ink = Color(0xFF10201C),
                quiet = Color(0xFF4B5E57),
                accent = Color(0xFF0A766C),
                onAccent = Color(0xFFFFFFFF),
                tint = Color(0xFFD3EBE6),
                strongTint = Color(0xFFB4DCD4),
            ),
        dark =
            SectionColors(
                page = Color(0xFF0E1412),
                card = Color(0xFF18211E),
                raised = Color(0xFF23302B),
                line = Color(0xFF2A3733),
                ink = Color(0xFFEEF4F1),
                quiet = Color(0xFFA3B4AE),
                accent = Color(0xFF5CCDBD),
                onAccent = Color(0xFF04201C),
                tint = Color(0xFF143A35),
                strongTint = Color(0xFF1E544C),
            ),
    ),
    FINANCE(
        light =
            SectionColors(
                page = Color(0xFFF6F2E7),
                card = Color(0xFFFFFFFF),
                raised = Color(0xFFEBE4D1),
                line = Color(0xFFDDD4BD),
                ink = Color(0xFF221B0C),
                quiet = Color(0xFF625740),
                accent = Color(0xFF775100),
                onAccent = Color(0xFFFFFFFF),
                tint = Color(0xFFF7E4B5),
                strongTint = Color(0xFFEFD38A),
            ),
        dark =
            SectionColors(
                page = Color(0xFF14120C),
                card = Color(0xFF211D13),
                raised = Color(0xFF302A1B),
                line = Color(0xFF3B3421),
                ink = Color(0xFFF6F2E8),
                quiet = Color(0xFFB8AF9A),
                accent = Color(0xFFF0B94A),
                onAccent = Color(0xFF2A1C00),
                tint = Color(0xFF3A2D0E),
                strongTint = Color(0xFF574415),
            ),
    ),
    ALERTS(
        light =
            SectionColors(
                page = Color(0xFFF1EFF8),
                card = Color(0xFFFFFFFF),
                raised = Color(0xFFE4DFF2),
                line = Color(0xFFD5CEE8),
                ink = Color(0xFF1A1429),
                quiet = Color(0xFF5A5170),
                accent = Color(0xFF5B3CC0),
                onAccent = Color(0xFFFFFFFF),
                tint = Color(0xFFE4DCFB),
                strongTint = Color(0xFFCDBFF6),
            ),
        dark =
            SectionColors(
                page = Color(0xFF121018),
                card = Color(0xFF1D1A27),
                raised = Color(0xFF2B2639),
                line = Color(0xFF383149),
                ink = Color(0xFFF3F0FA),
                quiet = Color(0xFFAEA6C2),
                accent = Color(0xFFBBA6FF),
                onAccent = Color(0xFF1D0F4A),
                tint = Color(0xFF2E2654),
                strongTint = Color(0xFF453A7A),
            ),
    ),
    SETTINGS(light = INBOX.light, dark = INBOX.dark),
}

/** The built-in palette for [section], used unless wallpaper colours are on. */
internal fun sectionColorScheme(
    section: AppSection,
    dark: Boolean,
): ColorScheme = if (dark) darkScheme(section.dark) else lightScheme(section.light)

private fun lightScheme(c: SectionColors): ColorScheme =
    lightColorScheme(
        primary = c.accent,
        onPrimary = c.onAccent,
        primaryContainer = c.tint,
        onPrimaryContainer = c.ink,
        inversePrimary = c.strongTint,
        secondary = c.quiet,
        onSecondary = Color.White,
        secondaryContainer = c.strongTint,
        onSecondaryContainer = c.ink,
        tertiary = Color(0xFF1A7340),
        onTertiary = Color.White,
        tertiaryContainer = Color(0xFFDFF3E1),
        onTertiaryContainer = Color(0xFF0F3D1E),
        background = c.page,
        onBackground = c.ink,
        surface = c.page,
        onSurface = c.ink,
        surfaceVariant = c.raised,
        onSurfaceVariant = c.quiet,
        surfaceTint = c.accent,
        inverseSurface = c.ink,
        inverseOnSurface = c.page,
        error = Color(0xFFB3261E),
        onError = Color.White,
        errorContainer = Color(0xFFFBDEDB),
        onErrorContainer = Color(0xFF7A1712),
        outline = c.quiet,
        outlineVariant = c.line,
        surfaceBright = c.card,
        surfaceDim = c.raised,
        surfaceContainerLowest = c.card,
        surfaceContainerLow = c.card,
        surfaceContainer = c.card,
        surfaceContainerHigh = c.raised,
        surfaceContainerHighest = c.raised,
    )

private fun darkScheme(c: SectionColors): ColorScheme =
    darkColorScheme(
        primary = c.accent,
        onPrimary = c.onAccent,
        primaryContainer = c.tint,
        onPrimaryContainer = c.ink,
        inversePrimary = c.strongTint,
        secondary = c.quiet,
        onSecondary = c.page,
        secondaryContainer = c.strongTint,
        onSecondaryContainer = c.ink,
        tertiary = Color(0xFF7FD49A),
        onTertiary = Color(0xFF06210F),
        tertiaryContainer = Color(0xFF10301A),
        onTertiaryContainer = Color(0xFFBCF0C6),
        background = c.page,
        onBackground = c.ink,
        surface = c.page,
        onSurface = c.ink,
        surfaceVariant = c.raised,
        onSurfaceVariant = c.quiet,
        surfaceTint = c.accent,
        inverseSurface = c.ink,
        inverseOnSurface = c.page,
        error = Color(0xFFFF9A8C),
        onError = Color(0xFF2B0703),
        errorContainer = Color(0xFF44201B),
        onErrorContainer = Color(0xFFFFDAD6),
        outline = c.quiet,
        outlineVariant = c.line,
        surfaceBright = c.raised,
        surfaceDim = c.page,
        surfaceContainerLowest = c.page,
        surfaceContainerLow = c.card,
        surfaceContainer = c.card,
        surfaceContainerHigh = c.raised,
        surfaceContainerHighest = c.raised,
    )

/** Whether the built-in palette is dark; null while wallpaper colours are in use. */
internal val LocalBuiltInPaletteDark = staticCompositionLocalOf<Boolean?> { null }

/** Switches the colours to [section]'s. Wallpaper colours, when on, stay as they are. */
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
