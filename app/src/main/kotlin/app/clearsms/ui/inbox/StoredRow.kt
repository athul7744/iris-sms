package app.clearsms.ui.inbox

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.clearsms.mms.MmsSnippet
import app.clearsms.ui.components.CategoryBadge
import app.clearsms.ui.components.MessageTextDirection
import app.clearsms.ui.components.SenderAvatar
import app.clearsms.ui.components.previewText

/**
 * A row in Archived, Starred and the Recycle bin: sender, message, then its category
 * and time. [action] is one button at the end; two would squeeze the text.
 */
@Composable
internal fun StoredRow(
    item: InboxItem,
    richAvatars: Boolean,
    /** The row's own tap handling. */
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    /** How many lines of the message show. */
    snippetLines: Int = 2,
    action: @Composable () -> Unit,
) {
    val message = item.message
    val colors = MaterialTheme.colorScheme
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .background(if (selected) colors.secondaryContainer else colors.surface)
                .padding(start = 16.dp, end = 4.dp, top = 10.dp, bottom = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (selected) {
            SelectedCheckAvatar()
        } else {
            SenderAvatar(
                name = item.display.name,
                richAvatars = richAvatars,
                photoUri = item.display.photoUri,
                isKnownSender = item.display.isKnownSender,
                glyph = item.glyph,
            )
        }
        Column(Modifier.weight(1f)) {
            Text(
                text = item.display.name,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                // An MMS may have no text: MmsSnippet names photos and
                // pending or failed downloads.
                text =
                    MmsSnippet.overrideRes(message)?.let { stringResource(it) } ?: remember(message.body) { previewText(message.body) },
                // The snippet reads in its own direction (GitHub #139).
                style = MaterialTheme.typography.bodyMedium.merge(MessageTextDirection.style),
                maxLines = snippetLines,
                overflow = TextOverflow.Ellipsis,
                color = colors.onSurfaceVariant,
            )
            Row(
                modifier = Modifier.padding(top = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CategoryBadge(category = message.category, sender = message.sender)
                Text(
                    text = item.timeLabel,
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.onSurfaceVariant,
                    maxLines = 1,
                )
            }
        }
        CompositionLocalProvider(LocalContentColor provides colors.onSurfaceVariant) { action() }
    }
}
