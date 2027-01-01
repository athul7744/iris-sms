package app.clearsms.ui.inbox

import android.Manifest
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Label
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.outlined.Archive
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Contacts
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Inbox
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.MarkEmailRead
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.NewReleases
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.NotificationsOff
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.SelectAll
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.paging.LoadState
import androidx.paging.compose.collectAsLazyPagingItems
import androidx.paging.compose.itemKey
import app.clearsms.R
import app.clearsms.domain.model.InboxPill
import app.clearsms.domain.model.SwipeAction
import app.clearsms.release.ReleaseCard
import app.clearsms.release.ReleaseViewModel
import app.clearsms.sms.DefaultSmsAppHelper
import app.clearsms.ui.applock.LocalAppLockPaused
import app.clearsms.ui.common.CrossScreenUndoEffect
import app.clearsms.ui.common.DeleteConfirmationText
import app.clearsms.ui.common.UndoUiEvent
import app.clearsms.ui.components.AppDropdownMenu
import app.clearsms.ui.components.AppSwitch
import app.clearsms.ui.components.AvatarDefaults
import app.clearsms.ui.components.DeleteConfirmationDialog
import app.clearsms.ui.components.EmptyState
import app.clearsms.ui.components.GroupHeader
import app.clearsms.ui.components.GroupedRow
import app.clearsms.ui.components.Motion
import app.clearsms.ui.components.OtpBanner
import app.clearsms.ui.components.PagedRowPlaceholder
import app.clearsms.ui.components.SelectionState
import app.clearsms.ui.components.SwipeDismissSnackbarHost
import app.clearsms.ui.components.SwipeableMessageItem
import app.clearsms.ui.components.TooltipIconButton
import app.clearsms.ui.components.awaitingFirstPage
import app.clearsms.ui.components.defaultLabel
import app.clearsms.ui.components.pressScale
import app.clearsms.ui.components.rememberToggleTick
import app.clearsms.ui.navigation.BottomBarSpace
import app.clearsms.ui.navigation.DockShape
import app.clearsms.ui.navigation.FilterDock
import app.clearsms.ui.navigation.FilterSegment
import app.clearsms.ui.navigation.LocalBottomBarShown
import app.clearsms.ui.navigation.ScrollToTopTitle
import app.clearsms.ui.navigation.SearchSettingsActions
import app.clearsms.ui.navigation.SectionTopBar
import app.clearsms.ui.navigation.bringItemIntoView
import app.clearsms.ui.navigation.clearOfSystemBar
import app.clearsms.ui.navigation.isFullyExpanded
import app.clearsms.ui.navigation.scrollToTopShowing
import app.clearsms.ui.rules.SenderRuleDialog
import app.clearsms.ui.rules.senderRuleSavedMessage
import app.clearsms.ui.theme.BarLabel
import com.google.accompanist.permissions.ExperimentalPermissionsApi
import com.google.accompanist.permissions.isGranted
import com.google.accompanist.permissions.rememberPermissionState
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

/** Main inbox: OTP banner, category filter chips and latest-per-sender threads. */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalPermissionsApi::class)
@Composable
fun InboxScreen(
    onOpenThread: (Long) -> Unit,
    onOpenMessage: (threadId: Long, messageId: Long) -> Unit,
    onCompose: () -> Unit,
    onSearch: () -> Unit,
    onSettings: () -> Unit,
    onCreateRule: (sender: String, body: String) -> Unit,
    onOpenArchived: () -> Unit,
    onOpenStarred: () -> Unit,
    onWhatsNew: () -> Unit,
    onOpenRelease: (version: String) -> Unit,
    /** Rolls the filters up from the bottom bar with the tab, and back down when it leaves. */
    filterMotion: Modifier = Modifier,
    viewModel: InboxViewModel = hiltViewModel(),
    releaseViewModel: ReleaseViewModel = hiltViewModel(),
) {
    val release by releaseViewModel.uiState.collectAsStateWithLifecycle()
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val items = viewModel.pagedItems.collectAsLazyPagingItems()
    val selection by viewModel.selection.collectAsStateWithLifecycle()
    val allSelectedPinned by viewModel.allSelectedPinned.collectAsStateWithLifecycle()
    var confirmDelete by remember { mutableStateOf(false) }
    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()
    // Hoisted so the title's tap-to-top (ScrollToTopTitle) can drive the list.
    val listState = rememberLazyListState()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val otpCopiedMessage = stringResource(R.string.otp_copied)

    val contactsPermission = rememberPermissionState(Manifest.permission.READ_CONTACTS)
    var hadContactsPermission by remember { mutableStateOf(contactsPermission.status.isGranted) }
    LaunchedEffect(contactsPermission.status.isGranted) {
        val granted = contactsPermission.status.isGranted
        if (granted && !hadContactsPermission) viewModel.onContactsPermissionGranted()
        hadContactsPermission = granted
    }

    // Android 13 and later ask before an app may notify; older versions never do.
    val notificationsPermission =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            rememberPermissionState(Manifest.permission.POST_NOTIFICATIONS) { granted ->
                if (!granted) viewModel.dismissNotificationsCard()
            }
        } else {
            null
        }
    val notificationsCardOpen by viewModel.notificationsCardOpen.collectAsStateWithLifecycle()
    val notificationsCard = notificationsCardOpen && notificationsPermission?.status?.isGranted == false

    // Gmail-style transient undo: every delete/archive surfaces a snackbar
    // whose UNDO reverts the staged action (deletes commit to the system
    // provider only after the window closes - see UndoManager).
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
    // The Undo for a conversation deleted from its own overflow menu, which
    // closed and returned here (issue #184).
    CrossScreenUndoEffect(snackbarHostState)

    // A mute must never be silent about itself: the confirmation names what
    // it covers (OTPs included, scam warnings kept) so nobody later wonders
    // why an OTP did not ping - the muted-bell glyph on the row is the
    // standing reminder.
    val mutedMessage = stringResource(R.string.mute_applied)
    val unmutedMessage = stringResource(R.string.mute_removed)
    LaunchedEffect(Unit) {
        viewModel.muteEventFlow.collect { event ->
            snackbarHostState.showSnackbar(
                message = if (event.muted) mutedMessage else unmutedMessage,
                duration = SnackbarDuration.Short,
            )
        }
    }

    // Losing the default-SMS role means new messages silently stop arriving.
    // Re-check on every resume so returning from the system role dialog (or
    // from another SMS app's settings) updates the banner live. Every check
    // also feeds the catch-up scheduler: regaining the role (or a cold-start
    // provider gap) imports the messages that landed while another app was
    // default.
    val context = LocalContext.current
    val appLockPaused = LocalAppLockPaused.current
    val defaultSmsBanner = remember { DefaultSmsBannerState() }
    val defaultSmsLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
            val held = DefaultSmsAppHelper.isDefaultSmsApp(context)
            viewModel.onSmsRoleChecked(held, regained = defaultSmsBanner.onRoleChecked(held))
        }
    LifecycleResumeEffect(Unit) {
        val held = DefaultSmsAppHelper.isDefaultSmsApp(context)
        viewModel.onSmsRoleChecked(held, regained = defaultSmsBanner.onRoleChecked(held))
        onPauseOrDispose { }
    }

    // The hidden Archived row (issue #184): folded to zero height between
    // the pills and the first conversation until a finger pull at the top
    // unfolds it. Only "open" is saved, so a return from a conversation keeps
    // a revealed row revealed.
    val reveal = rememberSaveable(saver = ArchivedRevealState.Saver) { ArchivedRevealState() }
    val thresholdPx = with(LocalDensity.current) { ArchivedRevealState.THRESHOLD.toPx() }
    SideEffect { reveal.thresholdPx = thresholdPx }
    // Screen reader, Switch Access or keyboard: the row is always shown and
    // there is no gesture to perform.
    val assistive = rememberAssistiveNavigationActive()
    // With no conversation anywhere (inbox and archive both empty) the inbox
    // shows its empty state instead of the list, so there is no row to pull
    // for: an empty Archived row there would only repeat that state.
    val importing = state.importing
    val inboxAndArchiveEmpty =
        state.loaded &&
            importing == null &&
            items.loadState.refresh is LoadState.NotLoading &&
            items.itemCount == 0 &&
            state.filter == InboxFilterState() &&
            state.archivedRow?.isEmpty != false
    val archivedRow = state.archivedRow.takeIf { state.loaded && importing == null && !inboxAndArchiveEmpty }
    val gestureAllowed =
        ArchivedRevealGesture.allowed(
            rowExists = archivedRow != null,
            selectionActive = selection.active,
            assistiveNavigation = assistive,
        )
    val currentGestureAllowed by rememberUpdatedState(gestureAllowed)
    val haptics = LocalHapticFeedback.current
    val revealConnection =
        remember(reveal, listState, scrollBehavior) {
            ArchivedRevealConnection(
                state = reveal,
                gestureAllowed = { currentGestureAllowed },
                listAtTop = { !listState.canScrollBackward },
                barFullyOpen = { scrollBehavior.state.isFullyExpanded() },
                onThresholdCrossed = { haptics.performHapticFeedback(HapticFeedbackType.GestureThresholdActivate) },
            )
        }
    LaunchedEffect(gestureAllowed) { if (!gestureAllowed) reveal.cancelPull() }
    // Archiving turned off (or the inbox emptied out entirely): fold, so the
    // row does not reappear already open.
    LaunchedEffect(archivedRow == null, state.loaded) { if (state.loaded && archivedRow == null) reveal.fold() }
    // "Folds again once scrolled out of view": the open row leaves the
    // viewport (it can only leave upwards) and folds while nobody sees it -
    // the list keeps its first visible conversation by key, so nothing jumps.
    // The row's list index: the shown banners come first.
    // Read through rememberUpdatedState so the effects below see a banner
    // appearing or leaving.
    // The banners the list shows, in order - ONE answer for the list itself
    // and for the Archived row's index below.
    val shownBanners =
        InboxBanners.shown(
            otp = state.latestOtp != null,
            defaultSms = defaultSmsBanner.visible,
            // One request at a time: the default SMS app gets contacts with it.
            contactsPermission = !defaultSmsBanner.visible && !contactsPermission.status.isGranted,
            notifications = !defaultSmsBanner.visible && contactsPermission.status.isGranted && notificationsCard,
            release = release.card != null,
            sorting = state.sortingBanner != null,
            appLockPaused = appLockPaused,
        )
    // The list keeps its first visible row in place by key, so a banner that
    // turns up a moment after the screen would sit out of sight above it.
    // At the top, stay at the top.
    val bannersBefore = remember { mutableStateOf(shownBanners) }
    SideEffect {
        if (bannersBefore.value != shownBanners) {
            bannersBefore.value = shownBanners
            if (listState.firstVisibleItemIndex == 0 && listState.firstVisibleItemScrollOffset == 0) listState.requestScrollToItem(0)
        }
    }
    val archivedRowIndex =
        InboxBanners.archivedRowIndex(
            shownBanners,
        )
    val currentRowIndex by rememberUpdatedState(archivedRowIndex)
    LaunchedEffect(reveal, listState) {
        snapshotFlow { reveal.isScrolledAway(listState.firstVisibleItemIndex, currentRowIndex) }
            .collect { scrolledAway -> if (scrolledAway) reveal.fold() }
    }
    // A pull that opens the row while banners fill a short window leaves it
    // below the viewport: bring it up, so the reveal is never invisible.
    LaunchedEffect(reveal, listState) {
        // collectLatest: a newer open/fold cancels a scroll still running.
        snapshotFlow { reveal.open }.collectLatest { open ->
            if (open && !reveal.dragging) {
                withFrameNanos { }
                listState.bringItemIntoView(currentRowIndex, ARCHIVED_ROW_KEY)
            }
        }
    }
    val archivedRowFocus = remember { FocusRequester() }
    val view = LocalView.current

    // "Always sort as…" is the one-step sender rule (issue #38): pick a
    // category, done. The full wizard stays one tap away inside the dialog.
    // Reached from the selection overflow; the SAME SenderRuleDialog the
    // conversation screen opens, so there is one rule-creation path.
    var senderRuleTarget by remember { mutableStateOf<Pair<String, String>?>(null) }
    senderRuleTarget?.let { (sender, body) ->
        SenderRuleDialog(
            sender = sender,
            onDismiss = { senderRuleTarget = null },
            onSaved = { saved ->
                senderRuleTarget = null
                // Saving re-sorted the sender's existing messages
                // (RuleScopeResolver -> recategorizeSenderCore), so the
                // selected row has just changed category and, under a
                // category pill, left the list: drop the selection now
                // rather than leave it pointing at a row that moved. A
                // Cancel keeps the selection - nothing moved.
                viewModel.exitSelection()
                scope.launch { snackbarHostState.showSnackbar(senderRuleSavedMessage(resources, saved)) }
            },
            onDetailedRule = {
                senderRuleTarget = null
                viewModel.exitSelection()
                onCreateRule(sender, body)
            },
        )
    }

    // System back exits selection mode instead of leaving the screen.
    BackHandler(enabled = selection.active) { viewModel.exitSelection() }

    val showArchivedLabel = stringResource(R.string.action_show_archived)
    val archivedRowDescription = archivedRow?.let { archivedRowDescription(it) }.orEmpty()
    Scaffold(
        // The reveal sits OUTSIDE the bar's connection on purpose - see
        // ArchivedRevealConnection for the ordering it relies on.
        modifier =
            Modifier
                .nestedScroll(revealConnection)
                .nestedScroll(scrollBehavior.nestedScrollConnection),
        snackbarHost = { SwipeDismissSnackbarHost(snackbarHostState) },
        topBar = {
            if (selection.active) {
                InboxSelectionBar(
                    selection = selection,
                    allSelectedPinned = allSelectedPinned,
                    // Single-item-only actions from the old long-press sheet
                    // live in the overflow when exactly one thread is selected.
                    singleItem =
                        if (selection.count == 1) {
                            items.itemSnapshotList.items.firstOrNull {
                                it.message.threadId == selection.selected.first()
                            }
                        } else {
                            null
                        },
                    archivingEnabled = state.archivingEnabled,
                    onClose = viewModel::exitSelection,
                    onDelete = { confirmDelete = true },
                    onArchive = viewModel::archiveSelected,
                    onToggleRead = viewModel::toggleReadSelected,
                    onTogglePin = viewModel::togglePinSelected,
                    onSelectAll = viewModel::selectAll,
                    singleItemMuted =
                        selection.count == 1 &&
                            items.itemSnapshotList.items
                                .firstOrNull { it.message.threadId == selection.selected.first() }
                                ?.let(state::isMuted) == true,
                    onBlock = { sender ->
                        viewModel.block(sender)
                        viewModel.exitSelection()
                    },
                    onToggleMute = { sender ->
                        viewModel.toggleMute(sender)
                        viewModel.exitSelection()
                    },
                    onAlwaysSortAs = { sender, body ->
                        // Selection stays until the dialog saves (see onSaved):
                        // a Cancel returns the user to the rows they had picked.
                        senderRuleTarget = sender to body
                    },
                )
            } else {
                SectionTopBar(
                    title = {
                        ScrollToTopTitle(
                            scrollBehavior = scrollBehavior,
                            listState = listState,
                            label = stringResource(R.string.nav_inbox),
                            // The non-gesture way to the Archived row for a
                            // screen reader: scroll up, unfold the row, focus it.
                            accessibilityActions =
                                if (archivedRow != null) {
                                    listOf(
                                        CustomAccessibilityAction(showArchivedLabel) {
                                            scope.launch {
                                                scrollToTopShowing(
                                                    listState = listState,
                                                    bar = scrollBehavior.state,
                                                    index = archivedRowIndex,
                                                    atTop = reveal::reveal,
                                                    isVisible = {
                                                        listState.layoutInfo.visibleItemsInfo.any { it.key == ARCHIVED_ROW_KEY }
                                                    },
                                                )
                                                withFrameNanos { }
                                                // Keyboard and Switch Access follow input
                                                // focus; a screen reader also hears where
                                                // it landed, focus or not.
                                                runCatching { archivedRowFocus.requestFocus() }
                                                if (archivedRowDescription.isNotEmpty()) {
                                                    @Suppress("DEPRECATION")
                                                    view.announceForAccessibility(archivedRowDescription)
                                                }
                                            }
                                            true
                                        },
                                    )
                                } else {
                                    emptyList()
                                },
                        )
                    },
                    actions = {
                        // New message sits in the bottom bar. With one tab
                        // there is no bar, so it comes here - first, as the
                        // tab's main action.
                        if (!LocalBottomBarShown.current) {
                            TooltipIconButton(
                                label = stringResource(R.string.action_compose),
                                onClick = onCompose,
                                icon = Icons.Outlined.Edit,
                            )
                        }
                        TooltipIconButton(
                            label = stringResource(R.string.starred_title),
                            onClick = onOpenStarred,
                            icon = Icons.Outlined.StarBorder,
                        )
                        SearchSettingsActions(onSearch = onSearch, onSettings = onSettings)
                    },
                    scrollBehavior = scrollBehavior,
                )
            }
        },
        bottomBar = {
            // The filters' card holds its own space for the bottom bar, so
            // the two overlap rather than stack.
            Box {
                // Every pill hidden = no row at all (see InboxPillConfig).
                if (state.pills.showsRow) {
                    if (state.loaded && importing == null && !inboxAndArchiveEmpty && !selection.active) {
                        FilterChipRow(
                            filter = state.filter,
                            unreadCounts = state.unreadCounts,
                            pills = state.pills,
                            onSelectPill = {
                                viewModel.selectPill(it)
                                // A new filter is a new list: start at its top.
                                scope.launch { listState.scrollToItem(0) }
                            },
                            modifier = filterMotion,
                        )
                    }
                }
                BottomBarSpace()
            }
        },
    ) { padding ->
        // Deliberately no pull-to-refresh: the gesture triggered a full
        // recategorization inline, which hung the UI on large inboxes.
        // Re-sorting is available via Settings → Messages → Sort messages again, which
        // runs in a WorkManager worker with progress.
        Box(
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(top = padding.calculateTopPadding())
                    // Tells the reveal when a finger (or stylus) goes down
                    // and lifts: only those gestures may pull. Observes on
                    // the Initial pass and consumes nothing.
                    .pointerInput(revealConnection) { observeFingers(revealConnection) },
        ) {
            val emptyLoaded = items.loadState.refresh is LoadState.NotLoading && items.itemCount == 0
            // See PagedListRestore: a first measure without the threads would
            // clamp the restored scroll position to the banners and pill row.
            val awaitingFirstPage = listState.awaitingFirstPage(items)
            val inCards = state.filter.pill == InboxPill.PROMOTIONAL
            // The last row can be scrolled clear of the filters and the bar.
            val listClearance = PaddingValues(bottom = 8.dp + padding.calculateBottomPadding())
            // Issue #63: until the settings have been READ, the whole body is
            // preference-derived defaults (the built-in pill set, an Unread
            // switch that may be hidden, swipe actions, the OTP banner's
            // handled id, avatars) - so nothing below composes. The bars
            // are stable chrome and stay; the body is simply
            // blank, NOT a spinner: the settings read completes within a
            // frame or two, so an indicator would itself flash (the shell
            // makes the same call while onboardingComplete is unknown). The
            // settled screen is not delayed - the first real emission was
            // already the moment the pills became the user's.
            if (!state.loaded) {
                // Settings not read yet: the body stays quiet (see above).
            } else if (inboxAndArchiveEmpty) {
                // Nothing in the inbox and nothing archived (or archiving
                // off). With an archive the list below stays, so the Archived
                // row and its pull still exist when every conversation is
                // archived.
                EmptyState(
                    icon = Icons.Outlined.Inbox,
                    title = stringResource(R.string.inbox_empty_title),
                    subtitle = stringResource(R.string.inbox_empty_subtitle),
                    modifier = Modifier.padding(bottom = padding.calculateBottomPadding()),
                )
            } else if (!awaitingFirstPage) {
                // Rows glide when one comes or goes, but follow the finger
                // exactly while the Archived row unfolds above them.
                var archivedMoving by remember { mutableStateOf(false) }
                val glide = if (archivedMoving || reveal.dragging) null else Motion.move<IntOffset>()
                LazyColumn(state = listState, modifier = Modifier.fillMaxSize(), contentPadding = listClearance) {
                    // Top banners in the PINNED precedence order (OTP >
                    // default-SMS > contacts > sorting) - the enum order IS
                    // the on-screen order; see InboxBannerSlot.
                    for (slot in shownBanners) {
                        when (slot) {
                            InboxBannerSlot.OTP -> {
                                state.latestOtp?.let { otp ->
                                    item(key = "otp_banner") {
                                        OtpBanner(
                                            code = otp.code,
                                            senderName = otp.senderName,
                                            displaySize = state.otpDisplaySize,
                                            onCopied = {
                                                viewModel.markOtpHandled(otp.messageId)
                                                scope.launch { snackbarHostState.showSnackbar(otpCopiedMessage) }
                                            },
                                            onDelete = {
                                                viewModel.markOtpHandled(otp.messageId)
                                                viewModel.delete(otp.messageId)
                                            },
                                            onDismiss = { viewModel.markOtpHandled(otp.messageId) },
                                            onOpenMessage = { onOpenMessage(otp.threadId, otp.messageId) },
                                            modifier = Modifier.animateItem().padding(horizontal = 16.dp, vertical = 6.dp),
                                        )
                                    }
                                }
                            }

                            InboxBannerSlot.DEFAULT_SMS -> {
                                item(key = "default_sms_banner") {
                                    DefaultSmsBanner(
                                        onSetDefault = {
                                            defaultSmsLauncher.launch(DefaultSmsAppHelper.createRequestIntent(context))
                                        },
                                        onDismiss = defaultSmsBanner::dismiss,
                                        modifier = Modifier.animateItem().padding(horizontal = 16.dp, vertical = 6.dp),
                                    )
                                }
                            }

                            InboxBannerSlot.APP_LOCK_PAUSED -> {
                                item(key = "app_lock_paused") {
                                    AppLockPausedBanner(
                                        onOpenSecuritySettings = {
                                            // A restricted profile may hide this screen; the
                                            // banner still says what is missing.
                                            runCatching { context.startActivity(Intent(Settings.ACTION_SECURITY_SETTINGS)) }
                                        },
                                        modifier = Modifier.animateItem().padding(horizontal = 16.dp, vertical = 6.dp),
                                    )
                                }
                            }

                            InboxBannerSlot.CONTACTS_PERMISSION -> {
                                item(key = "contacts_permission") {
                                    ContactsPermissionBanner(
                                        onGrant = { contactsPermission.launchPermissionRequest() },
                                        modifier = Modifier.animateItem().padding(horizontal = 16.dp, vertical = 6.dp),
                                    )
                                }
                            }

                            InboxBannerSlot.NOTIFICATIONS -> {
                                item(key = "notifications_permission") {
                                    NoticeCard(
                                        icon = Icons.Outlined.Notifications,
                                        text = stringResource(R.string.inbox_notifications_permission),
                                        actionLabel = stringResource(R.string.inbox_notifications_grant),
                                        onAction = { notificationsPermission?.launchPermissionRequest() },
                                        onDismiss = viewModel::dismissNotificationsCard,
                                        modifier = Modifier.animateItem().padding(horizontal = 16.dp, vertical = 6.dp),
                                    )
                                }
                            }

                            InboxBannerSlot.RELEASE -> {
                                release.card?.let { card ->
                                    item(key = "release") {
                                        ReleaseNotice(
                                            card = card,
                                            onOpen = {
                                                when (card) {
                                                    is ReleaseCard.Available -> {
                                                        onOpenRelease(card.version)
                                                    }

                                                    is ReleaseCard.Updated -> {
                                                        releaseViewModel.close(card)
                                                        onWhatsNew()
                                                    }
                                                }
                                            },
                                            onDismiss = { releaseViewModel.close(card) },
                                            modifier = Modifier.animateItem().padding(horizontal = 16.dp, vertical = 6.dp),
                                        )
                                    }
                                }
                            }

                            InboxBannerSlot.SORTING -> {
                                state.sortingBanner?.let { sorting ->
                                    item(key = "sorting_banner") {
                                        SortingProgressBanner(
                                            banner = sorting,
                                            modifier = Modifier.animateItem().padding(horizontal = 16.dp, vertical = 6.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                    // A large import: no conversations until all are in.
                    if (importing != null) {
                        item(key = "importing") { ImportProgressPanel(importing, Modifier.fillParentMaxHeight(0.7f)) }
                        return@LazyColumn
                    }
                    // Always emitted, empty when there is no row to show, so
                    // its presence never shifts the conversations' indices
                    // (scroll restore saves an index, not a key).
                    item(key = ARCHIVED_ROW_KEY, contentType = ARCHIVED_ROW_KEY) {
                        archivedRow?.let { summary ->
                            ArchivedRowSlot(
                                summary = summary,
                                reveal = reveal,
                                alwaysShown = assistive,
                                enabled = !selection.active,
                                focusRequester = archivedRowFocus,
                                onMoving = { archivedMoving = it },
                                onClick = onOpenArchived,
                            )
                        }
                    }
                    // The first group's title, with the "Unread only" switch at
                    // its end. The user can hide the switch in Settings (issue
                    // #49). Always emitted, like the Archived row above, so
                    // pinning a conversation never shifts the rows' indices.
                    item(key = "unread_toggle") {
                        val firstSection = if (items.itemCount > 0) items.peek(0)?.section else null
                        if (firstSection != null || state.showUnreadToggle) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).heightIn(min = 48.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Box(Modifier.weight(1f)) {
                                    firstSection?.let { InboxSectionTitle(stringResource(it.titleRes)) }
                                }
                                if (state.showUnreadToggle) {
                                    UnreadSwitch(
                                        unreadOnly = state.filter.unreadOnly,
                                        totalUnread = state.totalUnread,
                                        onToggleUnread = viewModel::toggleUnread,
                                    )
                                }
                            }
                        }
                    }
                    if (emptyLoaded) {
                        item(key = "empty_filter") {
                            Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                                Text(
                                    text =
                                        stringResource(
                                            if (state.filter == InboxFilterState()) {
                                                R.string.inbox_empty_all_archived
                                            } else {
                                                R.string.inbox_empty_filtered
                                            },
                                        ),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                    items(
                        count = items.itemCount,
                        key = items.itemKey { it.message.id },
                        contentType = { CONVERSATION_ROW },
                    ) { index ->
                        // Placeholders are on (see InboxViewModel.pagedItems): a
                        // row outside the loaded window is null and keeps a
                        // row's height - see PagedListRestore.
                        val item = items[index]
                        if (item == null) {
                            PagedRowPlaceholder(height = InboxRowPlaceholderHeight)
                            return@items
                        }
                        val threadId = item.message.threadId
                        val selected = selection.isSelected(threadId)
                        // A group's title is drawn inside its first row: a
                        // list item of its own would shift the paged rows'
                        // indices. While the row before is not loaded its
                        // group is unknown, and no title shows.
                        val before = if (index > 0) items.peek(index - 1) else null
                        val startsSection = before != null && before.section != item.section
                        val motion = Modifier.animateItem(fadeInSpec = null, placementSpec = glide, fadeOutSpec = Motion.change())
                        if (startsSection) {
                            GroupHeader(stringResource(item.section.titleRes), motion.padding(horizontal = 16.dp))
                        }
                        val row: @Composable (Modifier) -> Unit = { modifier ->
                            SwipeableMessageItem(
                                modifier = modifier,
                                // Swipes are disabled entirely while selecting.
                                startAction = if (selection.active) SwipeAction.NONE else state.swipeStart,
                                endAction = if (selection.active) SwipeAction.NONE else state.swipeEnd,
                                deadZone = state.swipeDeadZone,
                                onAction = { action ->
                                    when (action) {
                                        SwipeAction.ARCHIVE -> {
                                            viewModel.archive(item.message.id)
                                        }

                                        SwipeAction.DELETE -> {
                                            viewModel.delete(item.message.id)
                                        }

                                        SwipeAction.TOGGLE_READ -> {
                                            viewModel.markRead(item.message.id, read = !item.message.isRead)
                                        }

                                        SwipeAction.NONE -> {
                                            Unit
                                        }
                                    }
                                },
                            ) {
                                InboxRow(
                                    item = item,
                                    richAvatars = state.richAvatars,
                                    selected = selected,
                                    onCard = inCards,
                                    // Read only for a LOADED row: the null
                                    // placeholder above returned before this, so
                                    // a row whose page is still loading never
                                    // asks for a mute state or flashes the glyph.
                                    muted = state.isMuted(item),
                                    onClick = {
                                        if (selection.active) {
                                            viewModel.toggleSelection(threadId)
                                        } else {
                                            viewModel.markRead(item.message.id, read = true)
                                            onOpenThread(threadId)
                                        }
                                    },
                                    onLongClick = { viewModel.enterSelection(threadId) },
                                )
                            }
                        }
                        if (inCards) {
                            // One card per group, drawn a slice per row.
                            val after = if (index + 1 < items.itemCount) items.peek(index + 1) else null
                            val endsCard = index + 1 == items.itemCount || (after != null && after.section != item.section)
                            val slice = if (index == 0 || startsSection) 0 else 1
                            GroupedRow(
                                index = slice,
                                count = slice + if (endsCard) 1 else 2,
                                modifier = motion.padding(horizontal = 16.dp),
                                content = { row(Modifier) },
                            )
                        } else {
                            row(motion)
                        }
                    }
                }
            }
            // The pull's hint floats just below the unfolding row.
            val pulling by remember(reveal) { derivedStateOf { reveal.dragging && !reveal.open } }
            if (pulling && archivedRow != null) {
                val armed by remember(reveal) { derivedStateOf { reveal.armed } }
                ArchivedPullHint(
                    armed = armed,
                    modifier =
                        Modifier
                            .align(Alignment.TopCenter)
                            .offset {
                                val row = listState.layoutInfo.visibleItemsInfo.firstOrNull { it.key == ARCHIVED_ROW_KEY }
                                IntOffset(0, (row?.let { it.offset + it.size } ?: 0) + 8.dp.roundToPx())
                            },
                )
            }
        }
    }

    if (confirmDelete) {
        DeleteConfirmationDialog(
            title = stringResource(R.string.selection_delete_threads_title),
            text =
                stringResource(
                    DeleteConfirmationText.bodyRes(DeleteConfirmationText.Target.CONVERSATIONS, state.recycleBinEnabled),
                    selection.count,
                ),
            onConfirm = {
                confirmDelete = false
                viewModel.deleteSelected()
            },
            onDismiss = { confirmDelete = false },
        )
    }
}

/** Reports finger (or stylus) down and lift to [connection]; mouse and trackpad input never counts. */
private suspend fun PointerInputScope.observeFingers(connection: ArchivedRevealConnection) {
    awaitPointerEventScope {
        var down = false
        while (true) {
            val event = awaitPointerEvent(PointerEventPass.Initial)
            val fingers = event.changes.any { it.pressed && (it.type == PointerType.Touch || it.type == PointerType.Stylus) }
            if (fingers != down) {
                down = fingers
                if (fingers) connection.onFingerDown() else connection.onFingersUp()
            }
        }
    }
}

/**
 * The Archived row in its list slot: unfolds with the pull (snapping to the
 * finger while dragging, springing open or shut on release) or, under a
 * screen reader, Switch Access or keyboard, is simply always there. Fully
 * folded it composes nothing, so it can be neither focused nor read.
 */
@Composable
private fun ArchivedRowSlot(
    summary: ArchivedRowSummary,
    reveal: ArchivedRevealState,
    alwaysShown: Boolean,
    enabled: Boolean,
    focusRequester: FocusRequester,
    /** Whether the row is folding or unfolding by itself, after the finger has let go. */
    onMoving: (Boolean) -> Unit,
    onClick: () -> Unit,
) {
    // Snaps to the finger while dragging and springs open or shut on
    // release. Its value is read only in the row's layout phase, so a pull
    // recomposes nothing frame by frame.
    val fold = remember { Animatable(if (alwaysShown || reveal.open) 1f else 0f) }
    val currentAlwaysShown by rememberUpdatedState(alwaysShown)
    LaunchedEffect(reveal, fold) {
        snapshotFlow { if (currentAlwaysShown) 1f to true else reveal.targetFraction to reveal.dragging }
            .collectLatest { (target, follow) ->
                if (follow) fold.snapTo(target) else fold.animateTo(target, spring(stiffness = Spring.StiffnessMediumLow))
            }
    }
    val currentOnMoving by rememberUpdatedState(onMoving)
    LaunchedEffect(fold) { snapshotFlow { fold.isRunning }.collect { currentOnMoving(it) } }
    val shown by remember(fold) { derivedStateOf { fold.value > 0f } }
    if (!alwaysShown && !shown) return
    val tinted by remember(reveal) { derivedStateOf { reveal.open || reveal.armed } }
    ArchivedInboxRow(
        summary = summary,
        fraction = { if (currentAlwaysShown) 1f else fold.value },
        tinted = tinted || alwaysShown,
        enabled = enabled,
        onClick = onClick,
        focusRequester = focusRequester,
    )
}

/**
 * Contextual top bar shown while thread multi-select is active. Layout is
 * fixed by [SelectionBarLayout]: three inline icons plus one overflow menu,
 * so the "N selected" title stays fully visible even at six digits.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun InboxSelectionBar(
    selection: SelectionState<Long>,
    allSelectedPinned: Boolean,
    singleItem: InboxItem?,
    /** Whether [singleItem]'s sender is muted - flips the Mute entry to Unmute. */
    singleItemMuted: Boolean,
    /** Settings -> Messages -> Archived messages: without it the bar has no Archive. */
    archivingEnabled: Boolean,
    onClose: () -> Unit,
    onDelete: () -> Unit,
    onArchive: () -> Unit,
    onToggleRead: () -> Unit,
    onTogglePin: () -> Unit,
    onSelectAll: () -> Unit,
    onBlock: (sender: String) -> Unit,
    onToggleMute: (sender: String) -> Unit,
    onAlwaysSortAs: (sender: String, body: String) -> Unit,
) {
    var menuOpen by remember { mutableStateOf(false) }
    TopAppBar(
        title = {
            // titleMedium + single line: at the default titleLarge a
            // six-digit "999999 selected" wrapped out of view next to the
            // four action slots (measured on a 411dp-wide display).
            Text(
                text = stringResource(R.string.selection_count, selection.count),
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
            )
        },
        navigationIcon = {
            TooltipIconButton(
                label = stringResource(R.string.action_exit_selection),
                onClick = onClose,
                icon = Icons.Outlined.Close,
            )
        },
        actions = {
            // Inline icons, most-used first, rendered FROM
            // SelectionBarLayout.inlineActions so Archive cannot appear
            // while archiving is off.
            SelectionBarLayout.inlineActions(archivingEnabled).forEach { action ->
                when (action) {
                    SelectionAction.TOGGLE_READ -> {
                        TooltipIconButton(
                            label = stringResource(R.string.action_mark_read_unread),
                            onClick = onToggleRead,
                            icon = Icons.Outlined.MarkEmailRead,
                        )
                    }

                    SelectionAction.ARCHIVE -> {
                        TooltipIconButton(
                            label = stringResource(R.string.action_archive),
                            onClick = onArchive,
                            icon = Icons.Outlined.Archive,
                        )
                    }

                    SelectionAction.DELETE -> {
                        TooltipIconButton(
                            label = stringResource(R.string.ui_action_delete),
                            onClick = onDelete,
                            icon = Icons.Outlined.Delete,
                        )
                    }

                    else -> {
                        Unit
                    }
                }
            }
            TooltipIconButton(
                label = stringResource(R.string.action_more_options),
                onClick = { menuOpen = true },
                icon = Icons.Outlined.MoreVert,
            )
            AppDropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                // Entries and their single-thread gating come from the layout
                // object (SelectionBarLayoutTest), never re-decided here.
                val overflow =
                    SelectionBarLayout.overflowActions(
                        allSelectedPinned = allSelectedPinned,
                        singleThread = singleItem != null,
                        singleThreadMuted = singleItemMuted,
                    )
                overflow.forEach { action ->
                    when (action) {
                        // Pin flips to Unpin only when EVERY selected thread is
                        // already pinned; a mixed selection pins the rest.
                        SelectionAction.PIN, SelectionAction.UNPIN -> {
                            val unpin = action == SelectionAction.UNPIN
                            DropdownMenuItem(
                                text = { Text(stringResource(if (unpin) R.string.action_unpin else R.string.action_pin)) },
                                leadingIcon = {
                                    Icon(
                                        if (unpin) Icons.Filled.PushPin else Icons.Outlined.PushPin,
                                        contentDescription = null,
                                    )
                                },
                                onClick = {
                                    menuOpen = false
                                    onTogglePin()
                                },
                            )
                        }

                        SelectionAction.SELECT_ALL -> {
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.action_select_all)) },
                                leadingIcon = { Icon(Icons.Outlined.SelectAll, contentDescription = null) },
                                onClick = {
                                    menuOpen = false
                                    onSelectAll()
                                },
                            )
                        }

                        // One toggle, labelled by the current state: a muted
                        // thread offers Unmute, any other offers Mute.
                        SelectionAction.MUTE, SelectionAction.UNMUTE -> {
                            val unmute = action == SelectionAction.UNMUTE
                            DropdownMenuItem(
                                text = {
                                    Text(stringResource(if (unmute) R.string.action_unmute_sender else R.string.action_mute_sender))
                                },
                                leadingIcon = {
                                    Icon(
                                        if (unmute) Icons.Outlined.NotificationsActive else Icons.Outlined.NotificationsOff,
                                        contentDescription = null,
                                    )
                                },
                                onClick = {
                                    menuOpen = false
                                    singleItem?.let { onToggleMute(it.message.sender) }
                                },
                            )
                        }

                        SelectionAction.BLOCK -> {
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.action_block_sender)) },
                                leadingIcon = { Icon(Icons.Outlined.Block, contentDescription = null) },
                                onClick = {
                                    menuOpen = false
                                    singleItem?.let { onBlock(it.message.sender) }
                                },
                            )
                        }

                        SelectionAction.ALWAYS_SORT_AS -> {
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.action_always_sort_as)) },
                                leadingIcon = { Icon(Icons.AutoMirrored.Outlined.Label, contentDescription = null) },
                                onClick = {
                                    menuOpen = false
                                    singleItem?.let { onAlwaysSortAs(it.message.sender, it.message.body) }
                                },
                            )
                        }

                        // Inline-only actions never reach the overflow.
                        SelectionAction.TOGGLE_READ, SelectionAction.ARCHIVE, SelectionAction.DELETE -> {
                            Unit
                        }
                    }
                }
            }
        },
    )
}

/** A line about the app itself, with one action: a plain card, whose [iconTint] alone says how much it matters. */
@Composable
private fun NoticeCard(
    icon: ImageVector,
    text: String,
    actionLabel: String,
    onAction: () -> Unit,
    modifier: Modifier = Modifier,
    iconTint: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    onDismiss: (() -> Unit)? = null,
) {
    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(start = 16.dp, end = if (onDismiss == null) 16.dp else 4.dp, top = 12.dp, bottom = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(icon, contentDescription = null, tint = iconTint)
            Column(Modifier.weight(1f)) {
                Text(text = text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
                // Without a least width, a short label starts where the text does.
                TextButton(onClick = onAction, modifier = Modifier.defaultMinSize(minWidth = 1.dp), contentPadding = PaddingValues(0.dp)) {
                    Text(actionLabel, fontWeight = FontWeight.SemiBold)
                }
            }
            if (onDismiss != null) {
                TooltipIconButton(
                    label = stringResource(R.string.inbox_default_sms_dismiss),
                    onClick = onDismiss,
                    icon = Icons.Outlined.Close,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

/**
 * Persistent warning shown while Iris SMS is not the default SMS app:
 * without the role, new incoming messages never reach the app. Inline (not
 * a snackbar), dismissible for the session only.
 */
@Composable
private fun DefaultSmsBanner(
    onSetDefault: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    NoticeCard(
        icon = Icons.Outlined.Info,
        iconTint = MaterialTheme.colorScheme.error,
        text = stringResource(R.string.inbox_default_sms_banner),
        actionLabel = stringResource(R.string.onboarding_set_default),
        onAction = onSetDefault,
        onDismiss = onDismiss,
        modifier = modifier,
    )
}

/**
 * Lock app is on but paused: the phone has no screen lock, so there is
 * nothing to unlock with (GitHub #192). Not dismissible - it goes away when
 * a screen lock is set or Lock app is switched off.
 */
@Composable
private fun AppLockPausedBanner(
    onOpenSecuritySettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    NoticeCard(
        icon = Icons.Outlined.Info,
        text = stringResource(R.string.app_lock_paused_banner),
        actionLabel = stringResource(R.string.balance_no_lock_open_settings),
        onAction = onOpenSecuritySettings,
        modifier = modifier,
    )
}

/** A newer version is out, or this one has just been installed over an older one. */
@Composable
private fun ReleaseNotice(
    card: ReleaseCard,
    onOpen: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val available = card is ReleaseCard.Available
    NoticeCard(
        icon = Icons.Outlined.NewReleases,
        text =
            when (card) {
                is ReleaseCard.Available -> stringResource(R.string.inbox_update_available, card.version)
                is ReleaseCard.Updated -> stringResource(R.string.inbox_updated, card.version)
            },
        actionLabel = stringResource(if (available) R.string.inbox_update_open else R.string.settings_whats_new),
        onAction = onOpen,
        onDismiss = onDismiss,
        modifier = modifier,
    )
}

/** Compact prompt shown while READ_CONTACTS is missing. */
@Composable
private fun ContactsPermissionBanner(
    onGrant: () -> Unit,
    modifier: Modifier = Modifier,
) {
    NoticeCard(
        icon = Icons.Outlined.Contacts,
        text = stringResource(R.string.inbox_contacts_permission),
        actionLabel = stringResource(R.string.inbox_contacts_grant),
        onAction = onGrant,
        modifier = modifier,
    )
}

/**
 * Compact progress banner for a re-sort. Mirrors the Settings row's progress
 * (same worker progress data); indeterminate until the total is known.
 */
@Composable
private fun SortingProgressBanner(
    banner: SortingBanner,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
            Text(
                text = stringResource(if (banner.auto) R.string.inbox_sorting_banner else R.string.settings_sort_running),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(Modifier.height(8.dp))
            if (banner.total > 0) {
                LinearProgressIndicator(
                    progress = { banner.processed.toFloat() / banner.total },
                    modifier = Modifier.fillMaxWidth(),
                )
            } else {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }
        }
    }
}

/**
 * The "Unread" view-mode switch at the top of the list. A labeled
 * [Switch] (not a pill) so it reads as a mode toggle that composes with the
 * pills, rather than one more mutually-exclusive category; the label carries
 * the total unread count. Labeled, so it needs no long-press tooltip.
 */
@Composable
private fun UnreadSwitch(
    unreadOnly: Boolean,
    totalUnread: Int,
    onToggleUnread: () -> Unit,
) {
    Row(
        // One semantics node (Switch's own onCheckedChange is null below):
        // TalkBack reads "Unread · N, switch, on/off" as a single control.
        modifier =
            Modifier.minimumInteractiveComponentSize().toggleable(
                value = unreadOnly,
                role = Role.Switch,
                onValueChange = rememberToggleTick { onToggleUnread() },
            ),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text =
                if (totalUnread > 0) {
                    stringResource(R.string.inbox_unread_toggle_count, totalUnread)
                } else {
                    stringResource(R.string.filter_unread)
                },
            style = MaterialTheme.typography.labelLarge,
        )
        AppSwitch(checked = unreadOnly, onCheckedChange = null)
    }
}

/**
 * The filters, within the thumb's reach: the user's VISIBLE pills in their
 * order, then "All". Selection and keys go by [InboxPill] identity, never by
 * label. The card runs on behind the bottom bar, so the two look like one.
 */
@Composable
private fun FilterChipRow(
    filter: InboxFilterState,
    unreadCounts: Map<InboxPill, Int>,
    pills: InboxPillConfig,
    onSelectPill: (InboxPill) -> Unit,
    modifier: Modifier = Modifier,
) {
    FilterDock(
        selectedIndex = filter.pill?.let { pills.visible.indexOf(it) } ?: pills.visible.size,
        modifier = modifier,
    ) {
        items(pills.visible, key = { it.name }) { pill ->
            FilterSegment(
                label = pill.defaultLabel(),
                selected = filter.pill == pill,
                onClick = { onSelectPill(pill) },
                count = unreadCounts[pill] ?: 0,
            )
        }
        item(key = "all") {
            // Clears the category; tapping the selected pill still does too.
            FilterSegment(
                label = stringResource(R.string.inbox_filter_all),
                selected = filter.pill == null,
                onClick = { filter.pill?.let(onSelectPill) },
            )
        }
    }
}

/** Lets a conversation row reuse only another conversation row's layout. */
private const val CONVERSATION_ROW = "conversation"

/** Check-mark avatar replacing the sender avatar on selected rows. */
@Composable
internal fun SelectedCheckAvatar(size: Dp = AvatarDefaults.size) {
    // Pops in where the avatar was.
    val pop = remember { Animatable(0.7f) }
    LaunchedEffect(Unit) { pop.animateTo(1f, Motion.tap()) }
    Surface(
        modifier =
            Modifier.size(size).graphicsLayer {
                scaleX = pop.value
                scaleY = pop.value
            },
        shape = AvatarDefaults.shape,
        color = MaterialTheme.colorScheme.primary,
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
            Icon(
                Icons.Outlined.Check,
                contentDescription = stringResource(R.string.selection_selected),
                tint = MaterialTheme.colorScheme.onPrimary,
            )
        }
    }
}
