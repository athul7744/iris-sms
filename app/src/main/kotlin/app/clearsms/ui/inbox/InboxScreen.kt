package app.clearsms.ui.inbox

import android.Manifest
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.Animatable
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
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
import androidx.compose.material.icons.outlined.MarkEmailUnread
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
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
import app.clearsms.ui.components.CountedMenuItem
import app.clearsms.ui.components.DeleteConfirmationDialog
import app.clearsms.ui.components.EmptyState
import app.clearsms.ui.components.GroupHeader
import app.clearsms.ui.components.GroupedRow
import app.clearsms.ui.components.MenuAction
import app.clearsms.ui.components.MenuGroups
import app.clearsms.ui.components.Motion
import app.clearsms.ui.components.OtpBanner
import app.clearsms.ui.components.PagedRowPlaceholder
import app.clearsms.ui.components.PressMenuBox
import app.clearsms.ui.components.SelectMoreAction
import app.clearsms.ui.components.SelectionState
import app.clearsms.ui.components.SwipeDismissSnackbarHost
import app.clearsms.ui.components.SwipeableMessageItem
import app.clearsms.ui.components.TooltipIconButton
import app.clearsms.ui.components.awaitingFirstPage
import app.clearsms.ui.components.defaultLabel
import app.clearsms.ui.components.rememberToggleTick
import app.clearsms.ui.navigation.BottomBarSpace
import app.clearsms.ui.navigation.FilterDock
import app.clearsms.ui.navigation.FilterSegment
import app.clearsms.ui.navigation.LocalBottomBarShown
import app.clearsms.ui.navigation.ScrollToTopTitle
import app.clearsms.ui.navigation.SearchSettingsActions
import app.clearsms.ui.navigation.SectionTopBar
import app.clearsms.ui.rules.SenderRuleDialog
import app.clearsms.ui.rules.senderRuleSavedMessage
import com.google.accompanist.permissions.ExperimentalPermissionsApi
import com.google.accompanist.permissions.isGranted
import com.google.accompanist.permissions.rememberPermissionState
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

    // With no conversation anywhere (inbox and archive both empty) the inbox
    // shows its empty state instead of the list.
    val importing = state.importing
    val inboxAndArchiveEmpty =
        state.loaded &&
            importing == null &&
            items.loadState.refresh is LoadState.NotLoading &&
            items.itemCount == 0 &&
            state.filter == InboxFilterState() &&
            state.archivedCount == 0

    // The banners the list shows, in order.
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

    // "Always sort as…" is the one-step sender rule (issue #38): pick a
    // category, done. The full rule page stays one tap away inside the dialog.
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

    // The row whose menu is open, and whether it is selected only for that
    // menu: closing it then leaves nothing selected, and no bar shows.
    var menuFor by remember { mutableStateOf<Long?>(null) }
    var menuOnly by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(selection.active) { if (!selection.active) menuOnly = false }
    // Once the menu and whatever it opened are closed, nothing stays selected.
    LaunchedEffect(menuFor, confirmDelete, senderRuleTarget) {
        if (menuOnly && menuFor == null && !confirmDelete && senderRuleTarget == null) viewModel.exitSelection()
    }

    // The same actions in both places: the bar at the top, and the menu at the finger (closeMenu is then set).
    val selectionActions: @Composable (closeMenu: (() -> Unit)?) -> Unit = { closeMenu ->
        InboxSelectionBar(
            closeMenu = closeMenu,
            onSelectMore =
                if (menuOnly) {
                    {
                        menuFor = null
                        menuOnly = false
                    }
                } else {
                    null
                },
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
    }

    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        snackbarHost = { SwipeDismissSnackbarHost(snackbarHostState) },
        topBar = {
            if (selection.active && !menuOnly) {
                selectionActions(null)
            } else {
                SectionTopBar(
                    title = {
                        ScrollToTopTitle(
                            scrollBehavior = scrollBehavior,
                            listState = listState,
                            label = stringResource(R.string.nav_inbox),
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
                        SearchSettingsActions(onSearch = onSearch, onSettings = onSettings) { closeMenu ->
                            if (state.loaded && state.archivingEnabled) {
                                CountedMenuItem(
                                    icon = Icons.Outlined.Archive,
                                    label = stringResource(R.string.archived_title),
                                    count = state.archivedCount,
                                    spokenCount = R.plurals.inbox_archived_row_description,
                                    onClick = {
                                        closeMenu()
                                        onOpenArchived()
                                    },
                                )
                            }
                        }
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
                    if (state.loaded && importing == null && !inboxAndArchiveEmpty && (!selection.active || menuOnly)) {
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
                    .padding(top = padding.calculateTopPadding()),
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
                // off). With an archive the list below stays and says where the
                // conversations are.
                EmptyState(
                    icon = Icons.Outlined.Inbox,
                    title = stringResource(R.string.inbox_empty_title),
                    subtitle = stringResource(R.string.inbox_empty_subtitle),
                    modifier = Modifier.padding(bottom = padding.calculateBottomPadding()),
                )
            } else if (!awaitingFirstPage) {
                // Rows glide when one comes or goes.
                val glide = Motion.move<IntOffset>()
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
                    // The first group's title, with the "Unread only" switch at
                    // its end. The user can hide the switch in Settings (issue
                    // #49). Always emitted, so pinning a conversation never shifts
                    // the rows' indices (scroll restore saves an index, not a key).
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
                                            viewModel.deleteConversation(item.message.threadId)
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
                                PressMenuBox(
                                    menuOpen = menuFor == threadId,
                                    onDismiss = { menuFor = null },
                                    menu = {
                                        selectionActions { menuFor = null }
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
                                        onLongClick = {
                                            if (!selection.active) menuOnly = true
                                            if (!selected) viewModel.enterSelection(threadId)
                                            menuFor = threadId
                                        },
                                    )
                                }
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
    /** Set when the actions are a menu at the finger: closes it. Null draws the bar. */
    closeMenu: (() -> Unit)? = null,
    /** Stands in the menu for Select all while the row is marked for its menu alone. */
    onSelectMore: (() -> Unit)? = null,
) {
    var menuOpen by remember { mutableStateOf(false) }

    /** One action wherever it stands: its name, its picture and what it does. */
    @Composable
    fun specFor(action: SelectionAction): Triple<String, ImageVector, () -> Unit> =
        when (action) {
            SelectionAction.TOGGLE_READ -> {
                // One row names what will happen; several can hold both kinds.
                when (singleItem?.message?.isRead) {
                    null -> Triple(stringResource(R.string.action_mark_read_unread), Icons.Outlined.MarkEmailRead, onToggleRead)
                    true -> Triple(stringResource(R.string.action_mark_unread), Icons.Outlined.MarkEmailUnread, onToggleRead)
                    false -> Triple(stringResource(R.string.action_mark_read), Icons.Outlined.MarkEmailRead, onToggleRead)
                }
            }

            SelectionAction.ARCHIVE -> {
                Triple(stringResource(R.string.action_archive), Icons.Outlined.Archive, onArchive)
            }

            SelectionAction.DELETE -> {
                Triple(stringResource(R.string.ui_action_delete), Icons.Outlined.Delete, onDelete)
            }

            // Pin flips to Unpin only when EVERY selected thread is
            // already pinned; a mixed selection pins the rest.
            SelectionAction.PIN -> {
                Triple(stringResource(R.string.action_pin), Icons.Outlined.PushPin, onTogglePin)
            }

            SelectionAction.UNPIN -> {
                Triple(stringResource(R.string.action_unpin), Icons.Filled.PushPin, onTogglePin)
            }

            SelectionAction.SELECT_ALL -> {
                Triple(stringResource(R.string.action_select_all), Icons.Outlined.SelectAll, onSelectAll)
            }

            // One toggle, labelled by the current state: a muted
            // thread offers Unmute, any other offers Mute.
            SelectionAction.MUTE -> {
                Triple(stringResource(R.string.action_mute_sender), Icons.Outlined.NotificationsOff) {
                    singleItem?.let { onToggleMute(it.message.sender) }
                }
            }

            SelectionAction.UNMUTE -> {
                Triple(stringResource(R.string.action_unmute_sender), Icons.Outlined.NotificationsActive) {
                    singleItem?.let { onToggleMute(it.message.sender) }
                }
            }

            SelectionAction.BLOCK -> {
                Triple(stringResource(R.string.action_block_sender), Icons.Outlined.Block) {
                    singleItem?.let { onBlock(it.message.sender) }
                }
            }

            SelectionAction.ALWAYS_SORT_AS -> {
                Triple(stringResource(R.string.action_always_sort_as), Icons.AutoMirrored.Outlined.Label) {
                    singleItem?.let { onAlwaysSortAs(it.message.sender, it.message.body) }
                }
            }
        }

    // Entries and their single-thread gating come from the layout
    // object (SelectionBarLayoutTest), never re-decided here.
    val inline = SelectionBarLayout.inlineActions(archivingEnabled)
    val overflow =
        SelectionBarLayout.overflowActions(
            allSelectedPinned = allSelectedPinned,
            singleThread = singleItem != null,
            singleThreadMuted = singleItemMuted,
        )

    @Composable
    fun Entry(
        action: SelectionAction,
        close: () -> Unit,
    ) {
        val (label, icon, act) = specFor(action)
        MenuAction(
            label = label,
            icon = icon,
            danger = action == SelectionAction.DELETE,
            onClick = {
                close()
                act()
            },
        )
    }

    if (closeMenu != null) {
        MenuGroups(SelectionBarLayout.menuGroups(inline + overflow)) { action ->
            if (action == SelectionAction.SELECT_ALL && onSelectMore != null) {
                SelectMoreAction(onClick = onSelectMore)
            } else {
                Entry(action, closeMenu)
            }
        }
        return
    }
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
            inline.forEach { action ->
                val (label, icon, act) = specFor(action)
                TooltipIconButton(label = label, onClick = act, icon = icon)
            }
            TooltipIconButton(
                label = stringResource(R.string.action_more_options),
                onClick = { menuOpen = true },
                icon = Icons.Outlined.MoreVert,
            )
            AppDropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                overflow.forEach { action -> Entry(action) { menuOpen = false } }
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
