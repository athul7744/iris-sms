package app.clearsms.ui.inbox

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.RestoreFromTrash
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.clearsms.R
import app.clearsms.mms.MmsSnippet
import app.clearsms.ui.components.AppAlertDialog
import app.clearsms.ui.components.CategoryBadge
import app.clearsms.ui.components.DialogButton
import app.clearsms.ui.components.EmptyState
import app.clearsms.ui.components.GroupHeader
import app.clearsms.ui.components.MessageTextDirection
import app.clearsms.ui.components.SwipeDismissSnackbarHost
import app.clearsms.ui.components.TooltipIconButton
import app.clearsms.ui.navigation.DetailTitle
import app.clearsms.ui.navigation.DetailTopBar

/**
 * Recycle bin: deleted messages resting for 30 days. Reached from
 * Settings → Messages → Recycle bin. Rows restore back to the inbox (and
 * the system provider when possible) or are removed forever after a
 * confirmation; the top bar empties the whole bin.
 */
@Composable
fun BinScreen(
    onBack: () -> Unit,
    viewModel: BinViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    var confirmDeleteForever by remember { mutableStateOf<Long?>(null) }
    var confirmEmptyBin by remember { mutableStateOf(false) }
    // Non-null while a binned message is being previewed.
    var previewItem by remember { mutableStateOf<InboxItem?>(null) }

    val restoredMessage = stringResource(R.string.bin_restored)
    val restoredAppOnlyMessage = stringResource(R.string.bin_restored_app_only)
    LaunchedEffect(Unit) {
        viewModel.events.collect { event ->
            snackbarHostState.showSnackbar(
                when (event) {
                    BinEvent.Restored -> restoredMessage
                    BinEvent.RestoredAppOnly -> restoredAppOnlyMessage
                },
            )
        }
    }

    Scaffold(
        snackbarHost = { SwipeDismissSnackbarHost(snackbarHostState) },
        topBar = {
            DetailTopBar(
                title = { DetailTitle(stringResource(R.string.bin_title)) },
                onBack = onBack,
                actions = {
                    if (state.items.isNotEmpty()) {
                        TooltipIconButton(
                            label = stringResource(R.string.bin_empty_bin),
                            onClick = { confirmEmptyBin = true },
                            icon = Icons.Outlined.DeleteSweep,
                        )
                    }
                },
            )
        },
    ) { padding ->
        if (state.loaded && state.items.isEmpty()) {
            EmptyState(
                icon = Icons.Outlined.RestoreFromTrash,
                title = stringResource(R.string.bin_empty_title),
                subtitle = stringResource(R.string.bin_empty_subtitle),
                modifier = Modifier.padding(padding),
            )
            return@Scaffold
        }
        LazyColumn(modifier = Modifier.fillMaxSize().padding(padding)) {
            if (state.groups.isNotEmpty()) {
                item(key = "kept", contentType = "kept") {
                    Text(
                        text = stringResource(R.string.bin_kept),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 16.dp),
                    )
                }
            }
            state.groups.forEach { group ->
                item(key = "days_${group.daysLeft}", contentType = "header") {
                    GroupHeader(
                        title =
                            if (group.daysLeft == 0) {
                                stringResource(R.string.bin_gone_today)
                            } else {
                                pluralStringResource(R.plurals.bin_gone_in_days, group.daysLeft, group.daysLeft)
                            },
                        modifier = Modifier.padding(horizontal = 16.dp),
                    ) {
                        Text(
                            text = group.items.size.toString(),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                items(group.items, key = { it.message.id }, contentType = { "row" }) { item ->
                    BinRow(
                        item = item,
                        richAvatars = state.richAvatars,
                        onRestore = { viewModel.restore(item.message.id) },
                        onDeleteForever = { confirmDeleteForever = item.message.id },
                        onPreview = { previewItem = item },
                    )
                }
            }
        }
    }

    confirmDeleteForever?.let { messageId ->
        AppAlertDialog(
            onDismissRequest = { confirmDeleteForever = null },
            title = { Text(stringResource(R.string.bin_delete_forever_title)) },
            text = { Text(stringResource(R.string.bin_delete_forever_message)) },
            confirmButton = {
                DialogButton(
                    destructive = true,
                    onClick = {
                        confirmDeleteForever = null
                        viewModel.deleteForever(messageId)
                    },
                ) { Text(stringResource(R.string.bin_delete_forever)) }
            },
            dismissButton = {
                TextButton(onClick = { confirmDeleteForever = null }) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
        )
    }
    previewItem?.let { item ->
        val message = item.message
        AppAlertDialog(
            onDismissRequest = { previewItem = null },
            title = {
                Column {
                    Text(item.display.name, style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = item.timeLabel,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            },
            text = {
                // The whole body, scrollable: a long binned message is exactly
                // the case where the truncated row was not enough to decide.
                // Plain text, not linkified - this is a preview for a restore
                // or delete decision, and a stray tap opening a link (in what
                // may well be a blocked sender's message) would be a surprise.
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    CategoryBadge(category = message.category, sender = message.sender)
                    Spacer(Modifier.height(8.dp))
                    // A picture message with no text still says what it is.
                    MmsSnippet.overrideRes(message)?.let { Text(stringResource(it), style = MaterialTheme.typography.bodyMedium) }
                    // The body reads in its own direction (GitHub #139).
                    Text(text = message.body, style = MaterialTheme.typography.bodyMedium.merge(MessageTextDirection.style))
                }
            },
            confirmButton = {
                DialogButton(
                    onClick = {
                        previewItem = null
                        viewModel.restore(message.id)
                    },
                ) { Text(stringResource(R.string.bin_restore)) }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        previewItem = null
                        confirmDeleteForever = message.id
                    },
                ) { Text(stringResource(R.string.bin_delete_forever)) }
            },
        )
    }

    if (confirmEmptyBin) {
        AppAlertDialog(
            onDismissRequest = { confirmEmptyBin = false },
            title = { Text(stringResource(R.string.bin_empty_confirm_title)) },
            text = { Text(stringResource(R.string.bin_empty_confirm_message, state.items.size)) },
            confirmButton = {
                DialogButton(
                    destructive = true,
                    onClick = {
                        confirmEmptyBin = false
                        viewModel.emptyBin()
                    },
                ) { Text(stringResource(R.string.bin_empty_bin)) }
            },
            dismissButton = {
                TextButton(onClick = { confirmEmptyBin = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
        )
    }
}

@Composable
private fun BinRow(
    item: InboxItem,
    richAvatars: Boolean,
    onRestore: () -> Unit,
    onDeleteForever: () -> Unit,
    onPreview: () -> Unit,
) {
    val deleteForeverLabel = stringResource(R.string.bin_delete_forever)
    StoredRow(
        item = item,
        richAvatars = richAvatars,
        // Rows in the bin are truncated to two lines, which is rarely enough
        // to decide between restoring and deleting forever - tapping opens the
        // whole message, with Delete forever beside Restore.
        modifier =
            Modifier.clickable(onClick = onPreview).semantics {
                customActions =
                    listOf(
                        CustomAccessibilityAction(deleteForeverLabel) {
                            onDeleteForever()
                            true
                        },
                    )
            },
    ) {
        TooltipIconButton(
            label = stringResource(R.string.bin_restore),
            onClick = onRestore,
            icon = Icons.Outlined.RestoreFromTrash,
        )
    }
}
