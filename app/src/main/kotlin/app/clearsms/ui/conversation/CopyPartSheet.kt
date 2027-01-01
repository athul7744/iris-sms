package app.clearsms.ui.conversation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.clearsms.R
import app.clearsms.ui.components.AppSheet
import app.clearsms.ui.components.DialogButton
import app.clearsms.ui.components.QuietButton

/** The numbers, links and codes of one message, each copied with a tap; any other words by selecting them. */
@Composable
internal fun CopyPartSheet(
    body: String,
    code: String?,
    onDismiss: () -> Unit,
    onCopy: (MessagePart) -> Unit,
    onSelectText: () -> Unit,
) {
    val parts = remember(body, code) { MessageParts.find(body, code) }
    AppSheet(
        onDismissRequest = onDismiss,
        title = stringResource(R.string.action_copy_part),
        confirmButton = { DialogButton(onClick = onSelectText) { Text(stringResource(R.string.action_select_text)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    ) {
        Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (parts.isEmpty()) {
                Text(
                    text = body,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 4,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            parts.forEach { part -> PartRow(part, onClick = { onCopy(part) }) }
        }
    }
}

@Composable
private fun PartRow(
    part: MessagePart,
    onClick: () -> Unit,
) {
    QuietButton(onClick = onClick, modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)) {
        Column(Modifier.weight(1f)) {
            Text(
                text = part.name ?: stringResource(part.kind.labelRes()),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(text = part.text, style = MaterialTheme.typography.bodyLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        Icon(
            Icons.Outlined.ContentCopy,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(20.dp),
        )
    }
}

private fun MessagePart.Kind.labelRes(): Int =
    when (this) {
        MessagePart.Kind.CODE -> R.string.copy_part_code
        MessagePart.Kind.LINK -> R.string.copy_part_link
        MessagePart.Kind.EMAIL -> R.string.copy_part_email
        MessagePart.Kind.PHONE -> R.string.copy_part_phone
        MessagePart.Kind.UPI -> R.string.copy_part_upi
        MessagePart.Kind.AMOUNT -> R.string.copy_part_amount
        MessagePart.Kind.NUMBER -> R.string.copy_part_number
    }
