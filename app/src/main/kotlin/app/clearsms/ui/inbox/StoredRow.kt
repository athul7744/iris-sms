package app.clearsms.ui.inbox

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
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
 * A row in Archived and the Recycle bin: an inbox row with two lines of text
 * and its category, whose [actions] sit below the text so they never squeeze it.
 */
@Composable
internal fun StoredRow(
    item: InboxItem,
    richAvatars: Boolean,
    /** The row's own tap handling. */
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    actions: @Composable RowScope.() -> Unit,
) {
    val message = item.message
    val colors = MaterialTheme.colorScheme
    Column(
        modifier
            .fillMaxWidth()
            .background(if (selected) colors.secondaryContainer else colors.surface)
            .padding(horizontal = 16.dp),
    ) {
        Row(
            modifier = Modifier.padding(top = 12.dp, bottom = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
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
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = item.display.name,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f).alignByBaseline(),
                    )
                    Text(
                        text = item.timeLabel,
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.onSurfaceVariant,
                        modifier = Modifier.alignByBaseline(),
                    )
                }
                Text(
                    // An MMS may have no text: MmsSnippet names photos and
                    // pending or failed downloads.
                    text =
                        MmsSnippet.overrideRes(message)?.let { stringResource(it) } ?: remember(message.body) { previewText(message.body) },
                    // The snippet reads in its own direction (GitHub #139).
                    style = MaterialTheme.typography.bodyMedium.merge(MessageTextDirection.style),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    color = colors.onSurfaceVariant,
                )
                Row(modifier = Modifier.heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.weight(1f)) {
                        CategoryBadge(category = message.category)
                    }
                    // Out by the button's own padding, so the icons end where the text does.
                    Row(Modifier.offset(x = 12.dp)) {
                        CompositionLocalProvider(LocalContentColor provides colors.onSurfaceVariant) { actions() }
                    }
                }
            }
        }
        HorizontalDivider(color = colors.outlineVariant)
    }
}
