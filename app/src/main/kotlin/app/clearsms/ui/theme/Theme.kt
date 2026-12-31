package app.clearsms.ui.theme

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.os.Build
import android.view.Window
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import app.clearsms.domain.model.HeadingFont
import app.clearsms.domain.model.ThemeMode

/** App theme: the built-in palette, or wallpaper colours when [dynamicColor] is on (Android 12+). */
@Composable
fun ClearSmsTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    dynamicColor: Boolean = false,
    headingFont: HeadingFont = HeadingFont.DEFAULT,
    content: @Composable () -> Unit,
) {
    val darkTheme =
        when (themeMode) {
            ThemeMode.SYSTEM -> isSystemInDarkTheme()
            ThemeMode.LIGHT -> false
            ThemeMode.DARK -> true
        }
    // The bars' icons follow the app's theme, which may differ from the phone's.
    val window = LocalView.current.context.findWindow()
    if (window != null) {
        SideEffect {
            WindowCompat.getInsetsController(window, window.decorView).run {
                isAppearanceLightStatusBars = !darkTheme
                isAppearanceLightNavigationBars = !darkTheme
            }
        }
    }
    val wallpaper = dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    val colorScheme =
        if (wallpaper) {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        } else {
            remember(darkTheme) { sectionColorScheme(AppSection.INBOX, darkTheme) }
        }
    val semanticAmountColors = if (darkTheme) SemanticAmountColors.Dark else SemanticAmountColors.Light
    CompositionLocalProvider(
        LocalSemanticAmountColors provides semanticAmountColors,
        LocalHeadingFont provides headingFont,
        LocalBuiltInPaletteDark provides if (wallpaper) null else darkTheme,
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = remember(headingFont) { clearSmsTypography(headingFont) },
            shapes = ClearSmsShapes,
            content = content,
        )
    }
}

private tailrec fun Context.findWindow(): Window? =
    when (this) {
        is Activity -> window
        is ContextWrapper -> baseContext.findWindow()
        else -> null
    }
