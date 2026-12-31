package app.clearsms.ui.composemsg

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.clearsms.R
import app.clearsms.ui.common.rememberSendGate
import app.clearsms.ui.components.AttachmentPickerSheet
import app.clearsms.ui.components.GroupedRow
import app.clearsms.ui.components.MessageComposerBar
import app.clearsms.ui.components.ScheduleTimePicker
import app.clearsms.ui.components.SearchField
import app.clearsms.ui.components.SenderAvatar
import app.clearsms.ui.components.SwipeDismissSnackbarHost
import app.clearsms.ui.components.TooltipIconButton
import app.clearsms.ui.components.movingItem
import app.clearsms.ui.components.rememberAttachmentLaunchers
import app.clearsms.ui.components.rememberComposerInsertions
import app.clearsms.ui.components.rememberContactInsertLauncher
import app.clearsms.ui.conversation.SendStatus
import app.clearsms.ui.navigation.DetailTitle
import app.clearsms.ui.navigation.DetailTopBar

/** New message: recipient with contact suggestions, body, signature-aware send. */
@Composable
fun ComposeMessageScreen(
    onBack: () -> Unit,
    onOpenConversation: (Long) -> Unit,
    onShowConversation: (Long) -> Unit,
    viewModel: ComposeMessageViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val suggestions by viewModel.suggestions.collectAsStateWithLifecycle()
    val simState by viewModel.simState.collectAsStateWithLifecycle()
    val mmsAvailable by viewModel.mmsAvailableState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val notSentMessage = stringResource(R.string.message_not_sent)
    val retryLabel = stringResource(R.string.action_retry)
    val sendGate = rememberSendGate()
    var showSchedulePicker by rememberSaveable { mutableStateOf(false) }

    // Compose-bar attachments being staged for an MMS send, and the
    // attach sheet's visibility. Attachment state deliberately does not
    // persist in drafts this wave (text does): no rememberSaveable.
    val attachments by viewModel.attachments.collectAsStateWithLifecycle()
    val attachmentError by viewModel.attachmentError.collectAsStateWithLifecycle()
    val attachmentBudgetBytes by viewModel.attachmentBudgetBytes.collectAsStateWithLifecycle()
    var showAttachmentSheet by remember { mutableStateOf(false) }
    val attachmentLaunchers =
        rememberAttachmentLaunchers(
            onPicked = viewModel::addAttachments,
            cameraUriProvider = viewModel::cameraUri,
            onCameraDone = viewModel::onCameraResult,
        )
    // "Contact" in the same sheet inserts name + number as TEXT at the
    // field's cursor (GitHub #150), through the bar's own field state.
    val composerInsertions = rememberComposerInsertions()
    val pickContactForInsert = rememberContactInsertLauncher(onInsert = composerInsertions::insert)

    // Send feedback is IMMEDIATE and lives in the thread: the box clears on
    // tap (or on a confirmed schedule), and a successful dispatch navigates
    // into the new conversation, where the Sending->Sent bubble - or the
    // "Scheduled for <time>" bubble - reports the outcome. Only a dispatch
    // failure keeps the user here, with the body restored and a Retry
    // affordance.
    LaunchedEffect(Unit) {
        viewModel.openThreadFlow.collect { threadId -> onOpenConversation(threadId) }
    }
    // A picked recipient who already has a conversation is taken to it
    // (issue #119) - pushed over this screen, so a mis-tap is one Back away
    // from the composer with the text still in it.
    LaunchedEffect(Unit) {
        viewModel.showThreadFlow.collect { threadId -> onShowConversation(threadId) }
    }
    LaunchedEffect(state.sendStatus) {
        if (state.sendStatus == SendStatus.FAILED) {
            val result =
                snackbarHostState.showSnackbar(
                    message = notSentMessage,
                    actionLabel = retryLabel,
                    duration = SnackbarDuration.Long,
                )
            if (result == SnackbarResult.ActionPerformed) sendGate(viewModel::send)
        }
    }

    // One-time discoverability nudge: the first send from any compose bar
    // (per install) points at the invisible long-press-to-schedule.
    val scheduleTip = stringResource(R.string.conversation_schedule_tip)
    LaunchedEffect(Unit) {
        viewModel.scheduleTipFlow.collect { snackbarHostState.showSnackbar(scheduleTip) }
    }

    Scaffold(
        topBar = {
            DetailTopBar(title = { DetailTitle(stringResource(R.string.compose_title)) }, onBack = onBack)
        },
        snackbarHost = { SwipeDismissSnackbarHost(snackbarHostState) },
        bottomBar = {
            // The SAME compose bar as the conversation screen: SIM
            // indicator, send, long-press to schedule.
            MessageComposerBar(
                draft = state.body,
                onDraftChange = viewModel::onBodyChange,
                onSend = { sendGate(viewModel::send) },
                sim = simState,
                onCycleSim = viewModel::cycleSim,
                onScheduleSend = { sendGate { showSchedulePicker = true } },
                // Shown while the box is EXPANDED: the picked contact's name,
                // the typed number, or the screen title while neither exists.
                recipientLabel =
                    state.picked?.name
                        ?: state.recipient.ifBlank { stringResource(R.string.compose_title) },
                attachments = attachments,
                // Always offered: the sheet's Contact row is a TEXT feature;
                // MMS availability (issue #94) gates the sheet's attachment
                // rows, not the button.
                onAttachClick = { showAttachmentSheet = true },
                onRemoveAttachment = viewModel::removeAttachment,
                attachmentError = attachmentError,
                attachmentBudgetBytes = attachmentBudgetBytes,
                insertions = composerInsertions,
            )
        },
    ) { padding ->
        RecipientPicker(
            state = state,
            suggestions = suggestions,
            onRecipientChange = viewModel::onRecipientChange,
            onPick = viewModel::pickSuggestion,
            onClearPicked = viewModel::clearPicked,
            modifier = Modifier.fillMaxSize().padding(padding),
        )
    }

    // The compose-bar "+": Photo (photo picker) / Camera / Any file while
    // MMS is available, and Contact (inserted as text) always.
    if (showAttachmentSheet) {
        AttachmentPickerSheet(
            onDismiss = { showAttachmentSheet = false },
            launchers = attachmentLaunchers,
            mmsAvailable = mmsAvailable,
            onInsertContact = pickContactForInsert,
        )
    }

    if (showSchedulePicker) {
        ScheduleTimePicker(
            onDismiss = { showSchedulePicker = false },
            onConfirm = { atMs ->
                showSchedulePicker = false
                viewModel.schedule(atMs)
            },
        )
    }
}

/** Who the message goes to: the picked contact, or the "To" box and the contacts it matches. */
@Composable
internal fun RecipientPicker(
    state: ComposeUiState,
    suggestions: List<ContactSuggestion>,
    onRecipientChange: (String) -> Unit,
    onPick: (ContactSuggestion) -> Unit,
    onClearPicked: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier) {
        val picked = state.picked
        if (picked != null) {
            // The picked contact renders as NAME + chosen number; the value
            // sent stays the raw number held in state.recipient.
            GroupedRow(index = 0, count = 1, modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                ContactRow(picked) {
                    TooltipIconButton(
                        label = stringResource(R.string.compose_change_recipient),
                        onClick = onClearPicked,
                        icon = Icons.Outlined.Close,
                    )
                }
            }
        } else {
            // Forward / inbound share arrive with a prefilled BODY and an
            // empty recipient: focus goes straight to the recipient field
            // so the next keystroke picks who it goes to.
            val recipientFocus = remember { FocusRequester() }
            SearchField(
                query = state.recipient,
                onQueryChange = onRecipientChange,
                hint = stringResource(R.string.compose_recipient_hint),
                clearLabel = stringResource(R.string.compose_change_recipient),
                label = stringResource(R.string.compose_recipient),
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp).focusRequester(recipientFocus),
            )
            LaunchedEffect(Unit) { recipientFocus.requestFocus() }
            if (suggestions.isNotEmpty()) {
                LazyColumn(contentPadding = PaddingValues(vertical = 8.dp)) {
                    // Keyed on listKey (name NUL number), never on a bare
                    // concatenation: a duplicate key here is an
                    // IllegalArgumentException from the lazy list, i.e. a
                    // crash on the keystroke that surfaces the contact (#48).
                    items(suggestions, key = { it.listKey }) { suggestion ->
                        ContactRow(suggestion, movingItem().clickable { onPick(suggestion) })
                    }
                }
            }
        }
    }
}

@Composable
private fun ContactRow(
    contact: ContactSuggestion,
    modifier: Modifier = Modifier,
    trailing: (@Composable () -> Unit)? = null,
) {
    Row(
        modifier = modifier.fillMaxWidth().heightIn(min = 60.dp).padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SenderAvatar(name = contact.name, richAvatars = true, photoUri = contact.photoUri)
        Column(Modifier.weight(1f)) {
            Text(contact.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                contact.number,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        trailing?.invoke()
    }
}
