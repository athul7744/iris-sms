package app.clearsms.ui.inbox

import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.clearsms.R
import app.clearsms.mms.MmsSnippet
import app.clearsms.ui.components.AmountKind
import app.clearsms.ui.components.MessageTextDirection
import app.clearsms.ui.components.MutedIndicator
import app.clearsms.ui.components.MutedIndicatorIcon
import app.clearsms.ui.components.SenderAvatar
import app.clearsms.ui.components.previewText
import app.clearsms.ui.theme.LocalSemanticAmountColors

/** The height a row keeps before its page loads: an [InboxRow] with no tag. */
internal val InboxRowPlaceholderHeight = 69.dp

/** "Pinned" and "Recent" above their rows. */
@Composable
internal fun InboxSectionTitle(
    text: String,
    modifier: Modifier = Modifier,
) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleLarge,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier.semantics { heading() },
    )
}

/** One conversation: avatar, name and time, a one-line preview and at most one [InboxTag]. */
@Composable
internal fun InboxRow(
    item: InboxItem,
    richAvatars: Boolean,
    selected: Boolean,
    /** Draws the muted-bell glyph: the visible reason this thread never notifies. */
    muted: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    val message = item.message
    val unread = !message.isRead
    val colors = MaterialTheme.colorScheme
    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .background(if (selected) colors.secondaryContainer else colors.surface)
                .combinedClickable(
                    onClick = onClick,
                    onLongClick = onLongClick,
                    onLongClickLabel = stringResource(R.string.inbox_row_actions),
                ).padding(horizontal = 16.dp),
    ) {
        Row(
            modifier = Modifier.padding(vertical = 12.dp),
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
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = item.display.name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = if (unread) FontWeight.Bold else FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    // The shared muted glyph, the same one the conversation header draws.
                    if (muted) MutedIndicatorIcon(size = MutedIndicator.InboxRowSize)
                    if (item.pinned) {
                        Icon(
                            Icons.Outlined.PushPin,
                            contentDescription = stringResource(R.string.inbox_pinned),
                            tint = colors.onSurfaceVariant,
                            modifier = Modifier.size(14.dp),
                        )
                    }
                    Text(
                        text = item.timeLabel,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = if (unread) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (unread) colors.primary else colors.onSurfaceVariant,
                    )
                    if (unread) Box(Modifier.size(9.dp).background(colors.primary, CircleShape))
                }
                val draft = item.draftText
                if (draft != null) {
                    // Your unsent text replaces the last message; the accent
                    // marks it. A draft never bolds or moves the row.
                    Text(
                        text = stringResource(R.string.inbox_draft_preview, draft),
                        style = MaterialTheme.typography.bodyMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        color = colors.primary,
                    )
                } else {
                    Text(
                        // An MMS may have no text: MmsSnippet names photos and
                        // pending or failed downloads.
                        text =
                            MmsSnippet.overrideRes(message)?.let { stringResource(it) }
                                ?: remember(message.body) { previewText(message.body) },
                        // The snippet reads in its own direction (GitHub #139).
                        style = MaterialTheme.typography.bodyMedium.merge(MessageTextDirection.style),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        color = if (unread) colors.onSurface else colors.onSurfaceVariant,
                    )
                    item.tag?.let { InboxTagLabel(it, Modifier.padding(top = 6.dp)) }
                }
            }
        }
        HorizontalDivider(color = colors.outlineVariant)
    }
}

@Composable
private fun InboxTagLabel(
    tag: InboxTag,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val amounts = LocalSemanticAmountColors.current
    val text =
        when (tag) {
            is InboxTag.Bill -> {
                listOfNotNull(tag.amount, stringResource(R.string.alerts_due_on, tag.dueDate)).joinToString(" · ")
            }

            is InboxTag.Money -> {
                tag.amount
            }

            is InboxTag.Arriving -> {
                tag.date?.let { stringResource(R.string.inbox_tag_arriving_on, it) }
                    ?: stringResource(R.string.inbox_tag_arriving_today)
            }

            InboxTag.Scam -> {
                stringResource(R.string.subcategory_scam)
            }
        }
    val color: Color =
        when (tag) {
            is InboxTag.Bill -> colors.onPrimaryContainer
            is InboxTag.Money -> if (tag.kind == AmountKind.CREDIT) amounts.credit else amounts.debit
            is InboxTag.Arriving -> amounts.credit
            InboxTag.Scam -> colors.onErrorContainer
        }
    val background =
        when (tag) {
            is InboxTag.Bill -> colors.primaryContainer
            InboxTag.Scam -> colors.errorContainer
            else -> colors.surfaceVariant
        }
    Box(
        modifier =
            modifier
                .background(
                    background,
                    RoundedCornerShape(8.dp),
                ).heightIn(min = 24.dp)
                .padding(horizontal = 9.dp, vertical = 2.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            color = color,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
