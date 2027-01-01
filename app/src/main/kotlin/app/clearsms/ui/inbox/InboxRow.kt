package app.clearsms.ui.inbox

import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.clearsms.R
import app.clearsms.mms.MmsSnippet
import app.clearsms.ui.components.FactTag
import app.clearsms.ui.components.LocalAvatarBadges
import app.clearsms.ui.components.MessageTextDirection
import app.clearsms.ui.components.MutedIndicator
import app.clearsms.ui.components.MutedIndicatorIcon
import app.clearsms.ui.components.SenderAvatar
import app.clearsms.ui.components.inboxPreview
import app.clearsms.ui.theme.AppSection

/** The height a row keeps before its page loads: a read [InboxRow]. */
internal val InboxRowPlaceholderHeight = 76.dp

internal val InboxAvatarSize = 48.dp

/** Above this text size a fact moves to its own line, so it never squeezes the preview. */
private const val LARGE_TEXT_SCALE = 1.3f

/** The list's first title, on the Unread switch's line. The rest are a `GroupHeader`. */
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

/**
 * One conversation: avatar, name and time, a preview and at most one
 * [InboxTag]. A read message gets one line of preview and an unread one two,
 * so what is new stands out.
 */
@Composable
internal fun InboxRow(
    item: InboxItem,
    richAvatars: Boolean,
    selected: Boolean,
    /** Draws the muted-bell glyph: the visible reason this thread never notifies. */
    muted: Boolean,
    /** The row is part of a card rather than on the page itself. */
    onCard: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    val message = item.message
    val unread = !message.isRead
    val colors = MaterialTheme.colorScheme
    val background =
        when {
            selected -> colors.secondaryContainer
            onCard -> colors.surfaceContainerLow
            else -> colors.surface
        }
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .background(background)
                .combinedClickable(
                    onClick = onClick,
                    onLongClick = onLongClick,
                    onLongClickLabel = stringResource(R.string.inbox_row_actions),
                ).padding(horizontal = 16.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        if (selected) {
            SelectedCheckAvatar(InboxAvatarSize)
        } else {
            CompositionLocalProvider(LocalAvatarBadges provides false) {
                SenderAvatar(
                    name = item.display.name,
                    richAvatars = richAvatars,
                    photoUri = item.display.photoUri,
                    isKnownSender = item.display.isKnownSender,
                    glyph = item.glyph,
                    size = InboxAvatarSize,
                )
            }
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = item.display.name,
                    style = MaterialTheme.typography.titleMedium.copy(fontSize = 18.sp),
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
                    style = MaterialTheme.typography.labelMedium.copy(fontSize = 13.sp),
                    fontWeight = if (unread) FontWeight.SemiBold else FontWeight.Normal,
                    color = if (unread) colors.primary else colors.onSurfaceVariant,
                    modifier =
                        item.timeSpoken?.let { spoken -> Modifier.clearAndSetSemantics { contentDescription = spoken } } ?: Modifier,
                )
                if (unread) Box(Modifier.size(9.dp).background(colors.primary, CircleShape))
            }
            val preview = MaterialTheme.typography.bodyMedium.copy(fontSize = 15.sp)
            val draft = item.draftText
            if (draft != null) {
                // Your unsent text replaces the last message; the accent
                // marks it. A draft never bolds or moves the row.
                Text(
                    text = stringResource(R.string.inbox_draft_preview, draft),
                    style = preview,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    color = colors.primary,
                )
            } else {
                val largeText = LocalDensity.current.fontScale > LARGE_TEXT_SCALE
                Row(
                    verticalAlignment = if (unread) Alignment.Bottom else Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        // An MMS may have no text: MmsSnippet names photos and
                        // pending or failed downloads.
                        text =
                            MmsSnippet.overrideRes(message)?.let { stringResource(it) }
                                ?: remember(message.sender, message.body) { inboxPreview(message.sender, message.body) },
                        // The snippet reads in its own direction (GitHub #139).
                        style = preview.merge(MessageTextDirection.style),
                        maxLines = if (unread) 2 else 1,
                        overflow = TextOverflow.Ellipsis,
                        color = if (unread) colors.onSurface else colors.onSurfaceVariant,
                        modifier = Modifier.weight(1f),
                    )
                    if (!largeText) item.tag?.let { InboxTagLabel(it) }
                }
                if (largeText) item.tag?.let { InboxTagLabel(it, Modifier.align(Alignment.End).padding(top = 4.dp)) }
            }
        }
    }
}

@Composable
private fun InboxTagLabel(
    tag: InboxTag,
    modifier: Modifier = Modifier,
) {
    when (tag) {
        is InboxTag.Money -> {
            FactTag(tag.amount, home = AppSection.FINANCE, modifier = modifier)
        }

        is InboxTag.Bill -> {
            FactTag(stringResource(R.string.alerts_due_on, tag.dueDate), home = AppSection.ALERTS, modifier = modifier)
        }

        is InboxTag.Booked -> {
            FactTag(tag.date ?: stringResource(R.string.date_today), home = AppSection.ALERTS, modifier = modifier)
        }

        is InboxTag.Arriving -> {
            // The tag has room for the day alone; a screen reader hears what the day is for.
            val spoken =
                tag.date?.let { stringResource(R.string.inbox_tag_arriving_on, it) }
                    ?: stringResource(R.string.inbox_tag_arriving_today)
            FactTag(
                text = tag.date ?: stringResource(R.string.date_today),
                home = AppSection.ALERTS,
                modifier = modifier.clearAndSetSemantics { contentDescription = spoken },
            )
        }

        InboxTag.Scam -> {
            Text(
                text = stringResource(R.string.subcategory_scam),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onErrorContainer,
                maxLines = 1,
                modifier =
                    modifier
                        .background(MaterialTheme.colorScheme.errorContainer, RoundedCornerShape(9.dp))
                        .padding(horizontal = 8.dp, vertical = 3.dp),
            )
        }
    }
}
