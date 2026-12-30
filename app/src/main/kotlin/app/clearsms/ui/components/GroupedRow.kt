package app.clearsms.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.unit.dp

private val GroupRadius = 18.dp

/**
 * One row of a card that spans several lazy list items. Row [index] of
 * [count] draws its slice of the card, so a long list stays lazy and still
 * looks like one card. The list must not put space between the rows.
 */
@Composable
fun GroupedRow(
    index: Int,
    count: Int,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val first = index == 0
    val last = index == count - 1
    val top = if (first) GroupRadius else 0.dp
    val bottom = if (last) GroupRadius else 0.dp
    val line = MaterialTheme.colorScheme.outlineVariant
    Box(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(topStart = top, topEnd = top, bottomStart = bottom, bottomEnd = bottom))
            .background(MaterialTheme.colorScheme.surfaceContainerLow)
            .drawWithContent {
                drawContent()
                // The whole card's outline, moved so only this slice shows.
                val stroke = 1.dp.toPx()
                val radius = GroupRadius.toPx()
                val above = if (first) 0f else radius * 2
                val below = if (last) 0f else radius * 2
                clipRect {
                    drawRoundRect(
                        color = line,
                        topLeft = Offset(stroke / 2, stroke / 2 - above),
                        size = Size(size.width - stroke, size.height - stroke + above + below),
                        cornerRadius = CornerRadius(radius - stroke / 2),
                        style = Stroke(stroke),
                    )
                }
            },
    ) {
        content()
        if (!last) HorizontalDivider(Modifier.align(Alignment.BottomCenter).padding(horizontal = 16.dp), color = line)
    }
}
