package app.clearsms.ui.inbox

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.clearsms.R
import app.clearsms.ui.components.EmptyState
import app.clearsms.ui.components.SwipeDismissSnackbarHost
import app.clearsms.ui.components.TooltipIconButton
import app.clearsms.ui.navigation.DetailTitle
import app.clearsms.ui.navigation.DetailTopBar

/** Starred messages, newest first. A tap opens the conversation at that message. */
@Composable
fun StarredScreen(
    onOpenMessage: (threadId: Long, messageId: Long) -> Unit,
    onBack: () -> Unit,
    viewModel: StarredViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    val removedMessage = stringResource(R.string.star_removed)
    val undoLabel = stringResource(R.string.undo_action)
    LaunchedEffect(Unit) {
        viewModel.removedStarFlow.collect { messageId ->
            val result =
                snackbarHostState.showSnackbar(
                    message = removedMessage,
                    actionLabel = undoLabel,
                    duration = SnackbarDuration.Short,
                )
            if (result == SnackbarResult.ActionPerformed) viewModel.restoreStar(messageId)
        }
    }

    Scaffold(
        snackbarHost = { SwipeDismissSnackbarHost(snackbarHostState) },
        topBar = {
            DetailTopBar(title = { DetailTitle(stringResource(R.string.starred_title)) }, onBack = onBack)
        },
    ) { padding ->
        if (state.loaded && state.items.isEmpty()) {
            EmptyState(
                icon = Icons.Outlined.StarBorder,
                title = stringResource(R.string.starred_empty_title),
                subtitle = stringResource(R.string.starred_empty_subtitle),
                modifier = Modifier.padding(padding),
            )
            return@Scaffold
        }
        LazyColumn(modifier = Modifier.fillMaxSize().padding(padding)) {
            items(state.items, key = { it.message.id }) { item ->
                val message = item.message
                StoredRow(
                    item = item,
                    richAvatars = state.richAvatars,
                    snippetLines = 3,
                    modifier = Modifier.clickable { onOpenMessage(message.threadId, message.id) },
                ) {
                    TooltipIconButton(
                        label = stringResource(R.string.action_unstar),
                        onClick = { viewModel.removeStar(message.id) },
                        icon = Icons.Filled.Star,
                        tint = MaterialTheme.colorScheme.primary,
                    )
                }
            }
        }
    }
}
