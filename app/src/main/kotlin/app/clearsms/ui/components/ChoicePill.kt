package app.clearsms.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.clearsms.ui.theme.PillLabel

/** One of several choices on a card, where a [FilterPill] would blend in. */
@Composable
internal fun ChoicePill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val source = remember { MutableInteractionSource() }
    val fill by animateColorAsState(if (selected) colors.primary else colors.surfaceVariant, Motion.change(), label = "choice")
    val ink by animateColorAsState(if (selected) colors.onPrimary else colors.onSurface, Motion.change(), label = "choice name")
    Surface(
        selected = selected,
        onClick = onClick,
        modifier = Modifier.pressScale(source),
        shape = MaterialTheme.shapes.small,
        color = fill,
        contentColor = ink,
        interactionSource = source,
    ) {
        Text(
            text = label,
            style = PillLabel,
            maxLines = 1,
            modifier = Modifier.heightIn(min = 40.dp).wrapContentHeight().padding(horizontal = 14.dp, vertical = 6.dp),
        )
    }
}
