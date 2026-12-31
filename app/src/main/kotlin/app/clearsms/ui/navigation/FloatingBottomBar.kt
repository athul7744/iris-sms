package app.clearsms.ui.navigation

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.clearsms.R
import app.clearsms.ui.components.Motion
import app.clearsms.ui.components.pressScale
import app.clearsms.ui.theme.bubbleShape

/** Whether the tabs have a bottom bar to make room for; set once by the shell. */
val LocalBottomBarShown = staticCompositionLocalOf { false }

/** The bottom bar's fixed sizes. Its height never depends on the text size. */
object FloatingBar {
    val Height = 60.dp

    /** Above and below the items. */
    val Margin = 6.dp

    /** What a tab keeps clear at the bottom, on top of the system navigation bar. */
    val Reserved = Height + Margin * 2
}

/** The bottom bar's rounded top; the inbox's filters sit on the same surface, above it. */
val DockShape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)

/**
 * The bottom bar: the tabs and New message on one card. The list scrolls
 * under it; each tab reserves the space with [BottomBarSpace].
 */
@Composable
internal fun FloatingBottomBar(
    onCompose: () -> Unit,
    modifier: Modifier = Modifier,
    items: @Composable RowScope.() -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    // The bar stays while the tabs change under it, so its colours blend from one tab's to the next's.
    val card by animateColorAsState(colors.surfaceContainerLow, Motion.change(), label = "bar_card")
    val accent by animateColorAsState(colors.primary, Motion.change(), label = "bar_accent")
    val source = remember { MutableInteractionSource() }
    Surface(modifier = modifier.fillMaxWidth(), shape = DockShape, color = card) {
        Row(
            modifier =
                Modifier
                    .navigationBarsPadding()
                    .padding(horizontal = 10.dp, vertical = FloatingBar.Margin)
                    .height(FloatingBar.Height),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(Modifier.weight(1f).selectableGroup(), content = items)
            Surface(
                onClick = onCompose,
                shape = bubbleShape(16.dp),
                color = accent,
                contentColor = colors.onPrimary,
                interactionSource = source,
                modifier =
                    Modifier
                        .padding(
                            start = 8.dp,
                            end = 4.dp,
                        ).size(width = 60.dp, height = 48.dp)
                        .pressScale(source, pressed = 0.9f),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(Icons.Outlined.Add, contentDescription = stringResource(R.string.action_compose), modifier = Modifier.size(26.dp))
                }
            }
        }
    }
}

/** One tab: its icon over its name, in the tab's own colour when [selected]. */
@Composable
internal fun RowScope.FloatingBarItem(
    selected: Boolean,
    onClick: () -> Unit,
    icon: ImageVector,
    label: String,
) {
    val color by animateColorAsState(
        if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
        Motion.change(),
        label = "tab_color",
    )
    // The chosen tab's icon grows a little, with a bounce.
    val grown = animateFloatAsState(if (selected) 1.12f else 1f, Motion.tap(), label = "tab_icon")
    val haptics = LocalHapticFeedback.current
    val style = MaterialTheme.typography.labelMedium
    Column(
        modifier =
            Modifier
                .weight(1f)
                .fillMaxHeight()
                .clip(MaterialTheme.shapes.medium)
                .selectable(selected = selected, role = Role.Tab) {
                    if (!selected) haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                    onClick()
                },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(
            icon,
            contentDescription = null,
            tint = color,
            modifier =
                Modifier.size(24.dp).graphicsLayer {
                    scaleX = grown.value
                    scaleY = grown.value
                },
        )
        Text(
            text = label,
            style = style,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            // Long names and large text shrink before they are cut off.
            autoSize = TextAutoSize.StepBased(minFontSize = 9.sp, maxFontSize = style.fontSize),
            color = color,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** For a row above [BottomBarSpace]: keeps it off the system bar when there is no bottom bar to do so. */
@Composable
fun Modifier.clearOfSystemBar(): Modifier = if (LocalBottomBarShown.current) this else navigationBarsPadding()

/**
 * A tab's Scaffold `bottomBar`: empty space as tall as the bottom bar, so
 * the button and snackbar sit above it. Without a bar it takes no room and
 * the Scaffold falls back to the system insets.
 */
@Composable
fun BottomBarSpace() {
    if (LocalBottomBarShown.current) {
        Spacer(Modifier.navigationBarsPadding().height(FloatingBar.Reserved))
    }
}
