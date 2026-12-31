package app.clearsms.ui.navigation

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.clearsms.ui.theme.BarLabel

/** Whether the tabs have a bottom bar to make room for; set once by the shell. */
val LocalBottomBarShown = staticCompositionLocalOf { false }

/** The floating bar's fixed sizes. Its height never depends on the text size. */
object FloatingBar {
    val Height = 56.dp
    val Margin = 12.dp

    /** How far the fade reaches above the bar; short of the main button, 16dp above it. */
    val Fade = 12.dp

    /** What a tab keeps clear at the bottom, on top of the system navigation bar. */
    val Reserved = Height + Margin
}

/**
 * The bottom bar: a floating pill, with the page fading out behind it. The
 * list scrolls under it; each tab reserves the space with [BottomBarSpace].
 */
@Composable
internal fun FloatingBottomBar(
    modifier: Modifier = Modifier,
    items: @Composable RowScope.() -> Unit,
) {
    val page = MaterialTheme.colorScheme.surface
    Box(modifier.fillMaxWidth(), contentAlignment = Alignment.BottomCenter) {
        Box(
            Modifier
                .matchParentSize()
                .background(Brush.verticalGradient(0f to page.copy(alpha = 0f), 0.5f to page)),
        )
        Surface(
            modifier =
                Modifier
                    .navigationBarsPadding()
                    .padding(start = FloatingBar.Margin, end = FloatingBar.Margin, top = FloatingBar.Fade, bottom = FloatingBar.Margin)
                    .widthIn(max = 480.dp)
                    .fillMaxWidth()
                    .height(FloatingBar.Height),
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surfaceContainer,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            shadowElevation = 6.dp,
        ) {
            Row(
                modifier = Modifier.padding(4.dp).selectableGroup(),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                content = items,
            )
        }
    }
}

/** One tab: icon and name when [selected], the icon alone otherwise. */
@Composable
internal fun RowScope.FloatingBarItem(
    selected: Boolean,
    onClick: () -> Unit,
    icon: ImageVector,
    label: String,
) {
    Row(
        modifier =
            Modifier
                .weight(if (selected) 1.5f else 1f)
                .fillMaxHeight()
                .clip(CircleShape)
                .background(if (selected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent)
                .selectable(selected = selected, role = Role.Tab, onClick = onClick)
                .padding(horizontal = 8.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = icon,
            // The visible name already says it for the selected tab.
            contentDescription = if (selected) null else label,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(22.dp),
        )
        if (selected) {
            Spacer(Modifier.width(8.dp))
            Text(
                text = titleWithDot(label),
                style = BarLabel,
                // Long names and large text shrink before they are cut off.
                autoSize = TextAutoSize.StepBased(minFontSize = 9.sp, maxFontSize = BarLabel.fontSize),
                color = MaterialTheme.colorScheme.onPrimaryContainer,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
            )
        }
    }
}

/** For a row above [BottomBarSpace]: keeps it off the system bar when there is no floating bar to do so. */
@Composable
fun Modifier.clearOfSystemBar(): Modifier = if (LocalBottomBarShown.current) this else navigationBarsPadding()

/**
 * A tab's Scaffold `bottomBar`: empty space as tall as the floating bar, so
 * the button and snackbar sit above it. Without a bar it takes no room and
 * the Scaffold falls back to the system insets.
 */
@Composable
fun BottomBarSpace() {
    if (LocalBottomBarShown.current) {
        Spacer(Modifier.navigationBarsPadding().height(FloatingBar.Reserved))
    }
}
