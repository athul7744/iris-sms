package app.clearsms.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp

private val GroupRadius = 20.dp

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
    Box(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(topStart = top, topEnd = top, bottomStart = bottom, bottomEnd = bottom))
            .background(MaterialTheme.colorScheme.surfaceContainerLow),
    ) {
        content()
    }
}
