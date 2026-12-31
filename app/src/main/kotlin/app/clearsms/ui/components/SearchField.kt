package app.clearsms.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

/**
 * A one-line box: a filled box, with an X once there is text. [label] stays in
 * front of the text ("To"); [hint] shows only while it is empty.
 */
@Composable
fun SearchField(
    query: String,
    onQueryChange: (String) -> Unit,
    hint: String,
    clearLabel: String,
    modifier: Modifier = Modifier,
    label: String? = null,
) {
    val colors = MaterialTheme.colorScheme
    val style = MaterialTheme.typography.bodyLarge
    BasicTextField(
        value = query,
        onValueChange = onQueryChange,
        modifier = if (label == null) modifier else modifier.semantics { contentDescription = label },
        singleLine = true,
        textStyle = style.copy(color = colors.onSurface),
        cursorBrush = SolidColor(colors.primary),
        decorationBox = { field ->
            Row(
                modifier =
                    Modifier
                        .background(
                            colors.surfaceContainerLow,
                            MaterialTheme.shapes.medium,
                        ).heightIn(min = 50.dp)
                        .padding(start = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (label != null) {
                    Text(
                        text = label,
                        style = style,
                        color = colors.onSurfaceVariant,
                        // The field already carries it for screen readers.
                        modifier = Modifier.padding(end = 12.dp).clearAndSetSemantics {},
                    )
                }
                Box(Modifier.weight(1f)) {
                    if (query.isEmpty()) {
                        Text(hint, style = style, color = colors.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    field()
                }
                if (query.isNotEmpty()) {
                    TooltipIconButton(label = clearLabel, onClick = { onQueryChange("") }, icon = Icons.Outlined.Close)
                }
            }
        },
    )
}
