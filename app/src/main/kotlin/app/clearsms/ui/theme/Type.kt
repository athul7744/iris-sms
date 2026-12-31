package app.clearsms.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import app.clearsms.R
import app.clearsms.domain.model.HeadingFont

private val Fraunces = headingFamily(R.font.fraunces_semibold, R.font.fraunces_bold)
private val HankenGrotesk = headingFamily(R.font.hanken_semibold, R.font.hanken_bold)
private val Lora = headingFamily(R.font.lora_semibold, R.font.lora_bold)
private val BricolageGrotesque = headingFamily(R.font.bricolage_semibold, R.font.bricolage_bold)

private fun headingFamily(
    semibold: Int,
    bold: Int,
) = FontFamily(Font(semibold, FontWeight.SemiBold), Font(bold, FontWeight.Bold))

/**
 * The heading typeface. Android falls back to the system font for letters it
 * lacks, such as Hindi and Chinese. Built by scripts/build_fonts.py.
 */
val HeadingFont.family: FontFamily
    get() =
        when (this) {
            HeadingFont.FRAUNCES -> Fraunces
            HeadingFont.HANKEN_GROTESK -> HankenGrotesk
            HeadingFont.LORA -> Lora
            HeadingFont.BRICOLAGE_GROTESQUE -> BricolageGrotesque
        }

/** The user's heading typeface, for the styles outside [MaterialTheme]'s set. */
internal val LocalHeadingFont = staticCompositionLocalOf { HeadingFont.DEFAULT }

/** Everything that is not a heading. */
val Inter =
    FontFamily(
        Font(R.font.inter_regular, FontWeight.Normal),
        Font(R.font.inter_medium, FontWeight.Medium),
        Font(R.font.inter_semibold, FontWeight.SemiBold),
        Font(R.font.inter_bold, FontWeight.Bold),
    )

private fun heading(
    font: HeadingFont,
    size: TextUnit,
    lineHeight: TextUnit,
) = TextStyle(
    fontFamily = font.family,
    fontWeight = FontWeight.Bold,
    fontSize = size,
    lineHeight = lineHeight,
    letterSpacing = (-0.01).em,
)

private fun text(
    size: TextUnit,
    lineHeight: TextUnit,
    weight: FontWeight = FontWeight.Normal,
) = TextStyle(
    fontFamily = Inter,
    fontWeight = weight,
    fontSize = size,
    lineHeight = lineHeight,
)

/** Filter pills. */
val PillLabel: TextStyle = text(15.sp, 20.sp, FontWeight.Medium)

/** Buttons. */
val BarLabel: TextStyle = text(15.sp, 20.sp, FontWeight.SemiBold)

/** The name of a screen opened from another one. */
val DetailTitleStyle: TextStyle
    @Composable @ReadOnlyComposable
    get() = heading(LocalHeadingFont.current, 21.sp, 26.sp)

/** A row's amount and a card's figure. */
val AmountStyle: TextStyle
    @Composable @ReadOnlyComposable
    get() = heading(LocalHeadingFont.current, 17.sp, 22.sp).copy(fontFeatureSettings = "tnum")

/**
 * [font] for display, headline and large titles; Inter for the rest.
 * HeadlineMedium names a sheet, headlineSmall a page, titleLarge a section.
 * DisplaySmall is a code or the one main figure of Money and Due.
 * Nothing is smaller than 12sp.
 */
fun clearSmsTypography(font: HeadingFont) =
    Typography(
        displayLarge = heading(font, 57.sp, 64.sp),
        displayMedium = heading(font, 45.sp, 52.sp),
        displaySmall = heading(font, 44.sp, 50.sp),
        headlineLarge = heading(font, 32.sp, 40.sp),
        headlineMedium = heading(font, 26.sp, 32.sp),
        headlineSmall = heading(font, 30.sp, 36.sp),
        titleLarge = heading(font, 18.sp, 24.sp),
        titleMedium = text(16.sp, 24.sp, FontWeight.Medium),
        titleSmall = text(14.sp, 20.sp, FontWeight.Medium),
        bodyLarge = text(16.sp, 24.sp),
        bodyMedium = text(14.sp, 20.sp),
        bodySmall = text(12.sp, 16.sp),
        labelLarge = text(14.sp, 20.sp, FontWeight.Medium),
        labelMedium = text(12.sp, 16.sp, FontWeight.Medium),
        labelSmall = text(12.sp, 16.sp, FontWeight.Medium),
    )
