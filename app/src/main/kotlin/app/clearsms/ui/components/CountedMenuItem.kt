package app.clearsms.ui.components

import androidx.annotation.PluralsRes
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import app.clearsms.ui.common.rememberDisplayLocale
import java.text.NumberFormat

/**
 * A menu entry that opens a list, with how many things are in it at the end.
 * An empty list shows no number. [spokenCount] is what a screen reader says
 * instead of the label and the number: "Archived, 12 conversations".
 */
@Composable
fun CountedMenuItem(
    icon: ImageVector,
    label: String,
    count: Int,
    @PluralsRes spokenCount: Int,
    onClick: () -> Unit,
) {
    val locale = rememberDisplayLocale()
    val format = remember(locale) { NumberFormat.getIntegerInstance(locale) }
    val description = if (count > 0) pluralStringResource(spokenCount, count, count) else label
    DropdownMenuItem(
        text = { Text(text = label, modifier = Modifier.clearAndSetSemantics { contentDescription = description }) },
        leadingIcon = { Icon(icon, contentDescription = null) },
        trailingIcon =
            if (count > 0) {
                {
                    Text(
                        text = format.format(count),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.clearAndSetSemantics { },
                    )
                }
            } else {
                null
            },
        onClick = onClick,
    )
}
