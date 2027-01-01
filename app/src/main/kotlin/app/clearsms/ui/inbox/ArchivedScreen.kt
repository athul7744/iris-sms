package app.clearsms.ui.inbox

import androidx.activity.compose.BackHandler
import androidx.annotation.StringRes
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Archive
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.SelectAll
import androidx.compose.material.icons.outlined.Unarchive
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.paging.LoadState
import androidx.paging.compose.collectAsLazyPagingItems
import androidx.paging.compose.itemKey
import app.clearsms.R
import app.clearsms.ui.common.DeleteConfirmationText
import app.clearsms.ui.common.UndoUiEvent
import app.clearsms.ui.components.DeleteConfirmationDialog
import app.clearsms.ui.components.EmptyState
import app.clearsms.ui.components.MenuAction
import app.clearsms.ui.components.PagedRowPlaceholder
import app.clearsms.ui.components.PressMenuBox
import app.clearsms.ui.components.SelectMoreAction
import app.clearsms.ui.components.SwipeDismissSnackbarHost
import app.clearsms.ui.components.TooltipIconButton
import app.clearsms.ui.components.awaitingFirstPage
import app.clearsms.ui.navigation.DetailTitle
import app.clearsms.ui.navigation.DetailTopBar

/**
 * Archived conversations, with per-row and multi-select unarchive / delete.
 * Reached from the inbox's menu and from Settings. Archived threads never
 * appear in the inbox or its unread counts.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ArchivedScreen(
    onOpenThread: (Long) -> Unit,
    onBack: () -> Unit,
    viewModel: ArchivedViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val items = viewModel.pagedItems.collectAsLazyPagingItems()
    val listState = rememberLazyListState()
    val selection by viewModel.selection.collectAsStateWithLifecycle()
    var confirmDelete by remember { mutableStateOf(false) }
    var confirmDeleteRow by remember { mutableStateOf<InboxItem?>(null) }
    val snackbarHostState = remember { SnackbarHostState() }

    // Deletes are undoable: the snackbar's UNDO reverts the staged action
    // before its deferred provider commit (see UndoManager).
    val undoLabel = stringResource(R.string.undo_action)
    val resources = LocalContext.current.resources
    LaunchedEffect(Unit) {
        viewModel.undoEventFlow.collect { event ->
            val message =
                when (event) {
                    is UndoUiEvent.Deleted -> {
                        resources.getQuantityString(R.plurals.undo_deleted, event.count, event.count)
                    }

                    is UndoUiEvent.Archived -> {
                        resources.getQuantityString(R.plurals.undo_archived, event.count, event.count)
                    }
                }
            val result =
                snackbarHostState.showSnackbar(
                    message = message,
                    actionLabel = undoLabel,
                    duration = SnackbarDuration.Short,
                )
            if (result == SnackbarResult.ActionPerformed) viewModel.undo()
        }
    }

    BackHandler(enabled = selection.active) { viewModel.exitSelection() }

    // As in the inbox: the row whose menu is open, selected for that menu alone.
    var menuFor by remember { mutableStateOf<Long?>(null) }
    var menuOnly by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(selection.active) { if (!selection.active) menuOnly = false }
    LaunchedEffect(menuFor, confirmDelete) {
        if (menuOnly && menuFor == null && !confirmDelete) viewModel.exitSelection()
    }

    Scaffold(
        snackbarHost = { SwipeDismissSnackbarHost(snackbarHostState) },
        topBar = {
            if (selection.active && !menuOnly) {
                TopAppBar(
                    title = {
                        Text(
                            text = stringResource(R.string.selection_count, selection.count),
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                        )
                    },
                    navigationIcon = {
                        TooltipIconButton(
                            label = stringResource(R.string.action_exit_selection),
                            onClick = viewModel::exitSelection,
                            icon = Icons.Outlined.Close,
                        )
                    },
                    actions = {
                        TooltipIconButton(
                            label = stringResource(R.string.action_unarchive),
                            onClick = viewModel::unarchiveSelected,
                            icon = Icons.Outlined.Unarchive,
                        )
                        TooltipIconButton(
                            label = stringResource(R.string.ui_action_delete),
                            onClick = { confirmDelete = true },
                            icon = Icons.Outlined.Delete,
                        )
                        TooltipIconButton(
                            label = stringResource(R.string.action_select_all),
                            onClick = viewModel::selectAll,
                            icon = Icons.Outlined.SelectAll,
                        )
                    },
                )
            } else {
                DetailTopBar(title = { DetailTitle(stringResource(R.string.archived_title)) }, onBack = onBack)
            }
        },
    ) { padding ->
        if (items.loadState.refresh is LoadState.NotLoading && items.itemCount == 0) {
            EmptyState(
                icon = Icons.Outlined.Archive,
                title = stringResource(R.string.archived_empty_title),
                subtitle = stringResource(R.string.archived_empty_subtitle),
                modifier = Modifier.padding(padding),
            )
            return@Scaffold
        }
        if (listState.awaitingFirstPage(items)) return@Scaffold
        LazyColumn(state = listState, modifier = Modifier.fillMaxSize().padding(padding)) {
            items(count = items.itemCount, key = items.itemKey { it.message.id }) { index ->
                // A row outside the loaded pages is null and keeps a row's height.
                val item = items[index]
                if (item == null) {
                    PagedRowPlaceholder()
                    return@items
                }
                val threadId = item.message.threadId
                PressMenuBox(
                    menuOpen = menuFor == threadId,
                    onDismiss = { menuFor = null },
                    menu = {
                        MenuAction(
                            label = stringResource(R.string.action_unarchive),
                            icon = Icons.Outlined.Unarchive,
                            onClick = {
                                menuFor = null
                                viewModel.unarchiveSelected()
                            },
                        )
                        if (menuOnly) {
                            SelectMoreAction(
                                onClick = {
                                    menuFor = null
                                    menuOnly = false
                                },
                            )
                        }
                        MenuAction(
                            label = stringResource(R.string.ui_action_delete),
                            icon = Icons.Outlined.Delete,
                            danger = true,
                            onClick = {
                                menuFor = null
                                confirmDelete = true
                            },
                        )
                    },
                ) {
                    ArchivedRow(
                        item = item,
                        richAvatars = state.richAvatars,
                        selected = selection.isSelected(threadId),
                        // While selecting, the bar's buttons act for every marked row.
                        actionsEnabled = !selection.active,
                        onClick = {
                            if (selection.active) {
                                viewModel.toggleSelection(threadId)
                            } else {
                                onOpenThread(threadId)
                            }
                        },
                        onLongClick = {
                            if (!selection.active) menuOnly = true
                            if (!selection.isSelected(threadId)) viewModel.enterSelection(threadId)
                            menuFor = threadId
                        },
                        onUnarchive = { viewModel.unarchive(threadId) },
                        onDelete = { confirmDeleteRow = item },
                    )
                }
            }
        }
    }

    if (confirmDelete) {
        DeleteConfirmationDialog(
            title = stringResource(R.string.selection_delete_threads_title),
            text = stringResource(deleteBodyRes(state), selection.count),
            onConfirm = {
                confirmDelete = false
                viewModel.deleteSelected()
            },
            onDismiss = { confirmDelete = false },
        )
    }
    confirmDeleteRow?.let { item ->
        DeleteConfirmationDialog(
            title = stringResource(R.string.selection_delete_threads_title),
            text = stringResource(deleteBodyRes(state), 1),
            onConfirm = {
                confirmDeleteRow = null
                viewModel.delete(item.message.threadId)
            },
            onDismiss = { confirmDeleteRow = null },
        )
    }
}

/** Both archived delete dialogs (selection and per-row) share one wording decision. */
@StringRes
private fun deleteBodyRes(state: ArchivedUiState): Int =
    DeleteConfirmationText.bodyRes(DeleteConfirmationText.Target.CONVERSATIONS, state.recycleBinEnabled)

@Composable
private fun ArchivedRow(
    item: InboxItem,
    richAvatars: Boolean,
    selected: Boolean,
    actionsEnabled: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onUnarchive: () -> Unit,
    onDelete: () -> Unit,
) {
    val deleteLabel = stringResource(R.string.ui_action_delete)
    StoredRow(
        item = item,
        richAvatars = richAvatars,
        selected = selected,
        modifier =
            Modifier
                .combinedClickable(
                    onClick = onClick,
                    onLongClick = onLongClick,
                    onLongClickLabel = stringResource(R.string.inbox_row_actions),
                )
                // By touch, Delete is a long press away, in the row's menu.
                .semantics {
                    if (actionsEnabled) {
                        customActions =
                            listOf(
                                CustomAccessibilityAction(deleteLabel) {
                                    onDelete()
                                    true
                                },
                            )
                    }
                },
    ) {
        TooltipIconButton(
            label = stringResource(R.string.action_unarchive),
            onClick = onUnarchive,
            icon = Icons.Outlined.Unarchive,
            enabled = actionsEnabled,
        )
    }
}
