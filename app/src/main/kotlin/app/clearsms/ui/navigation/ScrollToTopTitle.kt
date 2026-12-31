package app.clearsms.ui.navigation

import androidx.compose.animation.core.animate
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.material3.TopAppBarState
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.sp
import app.clearsms.R
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch

/**
 * Pure decision for the title tap (issue #46): the Twitter/X gesture of
 * tapping the app title to return to the top of the list.
 */
object ScrollToTop {
    /** The tap always targets the FIRST item - banners and pill rows included. */
    const val TOP_INDEX = 0

    /**
     * Already at the very top (first item fully in view)? Then the list has
     * nothing to do and only the collapsed bar needs re-expanding.
     */
    fun isAtTop(
        firstVisibleItemIndex: Int,
        firstVisibleItemScrollOffset: Int,
    ): Boolean = firstVisibleItemIndex == TOP_INDEX && firstVisibleItemScrollOffset == 0
}

/**
 * The ONE title shared by every top-level tab's app bar (Inbox, Finance,
 * Alerts), so the three cannot drift: section name, tap-to-top and the same accessibility action. Tapping the name animates [listState]
 * back to its first item AND re-expands the bar if it had collapsed. Only
 * the name is clickable, and the click carries an accessibility label so a
 * screen reader announces the gesture.
 *
 * [accessibilityActions] are extra screen-reader actions on the title, next
 * to its "Scroll to top" click (the Inbox adds "Show archived", issue #184).
 * Finance and Alerts pass none.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScrollToTopTitle(
    scrollBehavior: TopAppBarScrollBehavior,
    listState: LazyListState,
    label: String,
    accessibilityActions: List<CustomAccessibilityAction> = emptyList(),
) {
    val scope = rememberCoroutineScope()
    Text(
        text = label,
        style = MaterialTheme.typography.headlineSmall,
        // Long names and large text shrink before they are cut off.
        autoSize = TextAutoSize.StepBased(minFontSize = 14.sp, maxFontSize = MaterialTheme.typography.headlineSmall.fontSize),
        modifier =
            Modifier
                .minimumInteractiveComponentSize()
                .clickable(
                    interactionSource = null,
                    indication = null,
                    onClickLabel = stringResource(R.string.action_scroll_to_top),
                    role = Role.Button,
                ) {
                    scope.launch { scrollToTop(listState, scrollBehavior.state) }
                }.then(
                    if (accessibilityActions.isEmpty()) {
                        Modifier
                    } else {
                        Modifier.semantics { customActions = accessibilityActions }
                    },
                ),
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}

/**
 * The tabs' app bar: one compact row that stays put while the list scrolls.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SectionTopBar(
    title: @Composable () -> Unit,
    actions: @Composable RowScope.() -> Unit,
    scrollBehavior: TopAppBarScrollBehavior,
) {
    TopAppBar(
        title = title,
        expandedHeight = TopBarHeight,
        actions = actions,
        scrollBehavior = scrollBehavior,
        colors = TopAppBarDefaults.topAppBarColors(scrolledContainerColor = MaterialTheme.colorScheme.surface),
    )
}

/**
 * A genuine scroll to the first item plus an explicit re-expansion of the
 * bar, run together so the two arrive in step.
 */
@OptIn(ExperimentalMaterial3Api::class)
suspend fun scrollToTop(
    listState: LazyListState,
    bar: TopAppBarState,
) = coroutineScope {
    launch {
        if (!ScrollToTop.isAtTop(listState.firstVisibleItemIndex, listState.firstVisibleItemScrollOffset)) {
            listState.animateScrollToItem(ScrollToTop.TOP_INDEX)
        }
    }
    launch {
        animate(initialValue = bar.heightOffset, targetValue = 0f) { value, _ -> bar.heightOffset = value }
        bar.contentOffset = 0f
    }
}

/**
 * The bar is fully open: none of it has collapsed yet. The inbox's Archived
 * pull (issue #184) may only start then, so a downward drag first opens a
 * collapsed bar exactly as before.
 */
@OptIn(ExperimentalMaterial3Api::class)
fun TopAppBarState.isFullyExpanded(): Boolean = collapsedFraction == 0f

/**
 * [scrollToTop], then [atTop], then - if the item at [index] is still not
 * on screen (banners can fill a short window) - scrolls it into view. The
 * inbox's "Show archived" action uses it to unfold the Archived row once
 * the list is at the top and bring it up.
 */
@OptIn(ExperimentalMaterial3Api::class)
suspend fun scrollToTopShowing(
    listState: LazyListState,
    bar: TopAppBarState,
    index: Int,
    atTop: () -> Unit,
    isVisible: () -> Boolean,
) {
    scrollToTop(listState, bar)
    atTop()
    withFrameNanos { }
    if (!isVisible()) listState.animateScrollToItem(index)
}

/**
 * Scrolls the item at [index] (identified by [key]) into view when it is
 * not fully on screen - the inbox uses it when a pull opens the Archived row
 * below the fold of a short window. Lives here with the other list scrolls
 * the tabs share, so no tab grows its own.
 */
suspend fun LazyListState.bringItemIntoView(
    index: Int,
    key: Any,
) {
    val info = layoutInfo
    val item = info.visibleItemsInfo.firstOrNull { it.key == key }
    if (item == null || item.offset + item.size > info.viewportEndOffset) animateScrollToItem(index)
}
