package app.clearsms.ui.navigation

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import app.clearsms.ui.components.Motion
import app.clearsms.ui.components.pressScale
import app.clearsms.ui.theme.BarLabel

/** How much of the filter before the selected one stays in view, in pixels. */
private const val PEEK = 120

/**
 * A tab's filters on the same card as the bottom bar, within the thumb's
 * reach. The card runs on behind the bar, so the two look like one: lay it
 * over [BottomBarSpace], not above it. [end] stays put while the filters scroll.
 */
@Composable
internal fun FilterDock(
    selectedIndex: Int,
    modifier: Modifier = Modifier,
    end: (@Composable () -> Unit)? = null,
    segments: LazyListScope.() -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val row = rememberLazyListState()
    // The selected filter may be off the edge.
    LaunchedEffect(selectedIndex) { row.scrollToItem(selectedIndex.coerceAtLeast(0), -PEEK) }
    Surface(modifier = modifier.fillMaxWidth(), shape = DockShape, color = colors.surfaceContainerLow) {
        Column {
            Row(
                modifier =
                    Modifier
                        .clearOfSystemBar()
                        .padding(start = 10.dp, end = 10.dp, top = 8.dp, bottom = if (LocalBottomBarShown.current) 0.dp else 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                LazyRow(
                    state = row,
                    modifier =
                        Modifier
                            .weight(1f)
                            .clip(MaterialTheme.shapes.medium)
                            .background(colors.surface),
                    contentPadding = PaddingValues(horizontal = 4.dp, vertical = 2.dp),
                    // Few filters spread over the strip; many scroll.
                    horizontalArrangement = Arrangement.SpaceBetween,
                    content = segments,
                )
                end?.invoke()
            }
            BottomBarSpace()
        }
    }
}

/** One filter in the strip: plain text, filled with the accent when [selected]; [count] is hidden at zero. */
@Composable
internal fun FilterSegment(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    count: Int = 0,
) {
    val colors = MaterialTheme.colorScheme
    val source = remember { MutableInteractionSource() }
    val haptics = LocalHapticFeedback.current
    val fill by animateColorAsState(if (selected) colors.primary else colors.surface, Motion.change(), label = "filter_fill")
    val ink by animateColorAsState(if (selected) colors.onPrimary else colors.onSurface, Motion.change(), label = "filter_ink")
    Surface(
        selected = selected,
        onClick = {
            haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
            onClick()
        },
        modifier = Modifier.pressScale(source),
        shape = MaterialTheme.shapes.small,
        color = fill,
        contentColor = ink,
        interactionSource = source,
    ) {
        Row(
            modifier = Modifier.heightIn(min = 44.dp).padding(horizontal = 12.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(label, style = BarLabel, maxLines = 1)
            if (count > 0) {
                Text(
                    text = count.toString(),
                    style = MaterialTheme.typography.labelLarge,
                    color = if (selected) colors.onPrimary else colors.onSurfaceVariant,
                    maxLines = 1,
                )
            }
        }
    }
}
