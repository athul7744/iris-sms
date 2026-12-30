package app.clearsms.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import app.clearsms.R

/**
 * Headings. Latin only: Android falls back to the system font for the
 * Hindi, Russian and Chinese translations. Built by scripts/build_fonts.py.
 */
val Fraunces =
    FontFamily(
        Font(R.font.fraunces_semibold, FontWeight.SemiBold),
        Font(R.font.fraunces_bold, FontWeight.Bold),
    )

/** Everything that is not a heading. */
val Inter =
    FontFamily(
        Font(R.font.inter_regular, FontWeight.Normal),
        Font(R.font.inter_medium, FontWeight.Medium),
        Font(R.font.inter_semibold, FontWeight.SemiBold),
        Font(R.font.inter_bold, FontWeight.Bold),
    )

private fun heading(
    size: TextUnit,
    lineHeight: TextUnit,
) = TextStyle(
    fontFamily = Fraunces,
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

/** Pills, the main button and the bottom bar's label. */
val PillLabel = heading(15.sp, 20.sp)

/**
 * Fraunces for display, headline and large titles; Inter for the rest.
 * DisplaySmall is used for OTP codes and the finance summary figure.
 * Nothing is smaller than 12sp.
 */
val ClearSmsTypography =
    Typography(
        displayLarge = heading(57.sp, 64.sp),
        displayMedium = heading(45.sp, 52.sp),
        displaySmall = heading(36.sp, 44.sp),
        headlineLarge = heading(32.sp, 40.sp),
        headlineMedium = heading(28.sp, 36.sp),
        headlineSmall = heading(24.sp, 32.sp),
        titleLarge = heading(22.sp, 28.sp),
        titleMedium = text(16.sp, 24.sp, FontWeight.Medium),
        titleSmall = text(14.sp, 20.sp, FontWeight.Medium),
        bodyLarge = text(16.sp, 24.sp),
        bodyMedium = text(14.sp, 20.sp),
        bodySmall = text(12.sp, 16.sp),
        labelLarge = text(14.sp, 20.sp, FontWeight.Medium),
        labelMedium = text(12.sp, 16.sp, FontWeight.Medium),
        labelSmall = text(12.sp, 16.sp, FontWeight.Medium),
    )
