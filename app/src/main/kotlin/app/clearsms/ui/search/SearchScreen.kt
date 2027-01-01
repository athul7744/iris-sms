package app.clearsms.ui.search

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.SearchOff
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.paging.LoadState
import androidx.paging.compose.collectAsLazyPagingItems
import androidx.paging.compose.itemKey
import app.clearsms.R
import app.clearsms.data.repository.SearchQueryFormat
import app.clearsms.domain.model.InboxPill
import app.clearsms.mms.MmsSnippet
import app.clearsms.ui.common.RelativeTime
import app.clearsms.ui.common.rememberRelativeTimeStrings
import app.clearsms.ui.components.CategoryBadge
import app.clearsms.ui.components.EmptyState
import app.clearsms.ui.components.FilterPill
import app.clearsms.ui.components.MessageTextDirection
import app.clearsms.ui.components.PagedRowPlaceholder
import app.clearsms.ui.components.SearchField
import app.clearsms.ui.components.SenderAvatar
import app.clearsms.ui.components.awaitingFirstPage
import app.clearsms.ui.components.defaultLabel
import app.clearsms.ui.components.displayName
import app.clearsms.ui.components.movingItem
import app.clearsms.ui.components.previewText
import app.clearsms.ui.navigation.DetailTitle
import app.clearsms.ui.navigation.DetailTopBar

/** Full-text search with category and date filters and highlighted matches. */
@Composable
fun SearchScreen(
    onOpenThread: (threadId: Long, messageId: Long) -> Unit,
    onBack: () -> Unit,
    viewModel: SearchViewModel = hiltViewModel(),
) {
    val query by viewModel.query.collectAsStateWithLifecycle()
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val results = viewModel.pagedResults.collectAsLazyPagingItems()
    // Hoisted so the restored position can wait for the first page - see
    // PagedListRestore.
    val listState = rememberLazyListState()
    val focusRequester = remember { FocusRequester() }

    LaunchedEffect(Unit) { focusRequester.requestFocus() }

    Scaffold(
        topBar = {
            Column {
                DetailTopBar(title = { DetailTitle(stringResource(R.string.action_search)) }, onBack = onBack)
                SearchField(
                    query = query,
                    onQueryChange = viewModel::onQueryChange,
                    hint = stringResource(R.string.search_hint),
                    clearLabel = stringResource(R.string.search_clear),
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp).focusRequester(focusRequester),
                )
            }
        },
    ) { padding ->
        if (listState.awaitingFirstPage(results)) return@Scaffold
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(bottom = 16.dp),
        ) {
            item(key = "category_filters") {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(InboxPill.SEARCHABLE, key = { it.name }) { pill ->
                        FilterPill(
                            selected = state.pill == pill,
                            onClick = { viewModel.togglePill(pill) },
                            label = pill.defaultLabel(),
                        )
                    }
                }
            }
            item(key = "date_filters") {
                LazyRow(
                    modifier = Modifier.padding(bottom = 8.dp),
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(DateFilter.entries.toList(), key = { it.name }) { date ->
                        FilterPill(
                            selected = state.dateFilter == date,
                            onClick = { viewModel.setDateFilter(date) },
                            label = date.displayName(),
                        )
                    }
                }
            }
            if (state.belowMinLength) {
                item(key = "min_length_hint") {
                    Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                        Text(
                            text =
                                stringResource(
                                    R.string.search_min_length_hint,
                                    SearchQueryFormat.MIN_QUERY_LENGTH,
                                ),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            val settled = results.loadState.refresh is LoadState.NotLoading
            if (state.searched && settled && results.itemCount == 0) {
                item(key = "no_results") {
                    EmptyState(
                        icon = Icons.Outlined.SearchOff,
                        title = stringResource(R.string.search_no_results_title),
                        subtitle = stringResource(R.string.search_no_results_subtitle),
                        modifier = movingItem().fillMaxWidth().padding(top = 48.dp),
                    )
                }
            }
            items(
                count = results.itemCount,
                key = results.itemKey { it.message.id },
            ) { index ->
                // Placeholders are on (see SearchViewModel): a result outside
                // the loaded window is null and keeps a row's height.
                val item = results[index]
                if (item == null) {
                    PagedRowPlaceholder(height = SearchRowPlaceholderHeight)
                    return@items
                }
                SearchRow(
                    item = item,
                    query = query,
                    richAvatars = state.richAvatars,
                    onClick = { onOpenThread(item.message.threadId, item.message.id) },
                    modifier = if (index < SMOOTH_ROWS) movingItem() else Modifier,
                )
            }
        }
    }
}

/**
 * The rows that fade and move as the results change. Further down, a row
 * also takes a placeholder's place while the list scrolls; those must not.
 */
private const val SMOOTH_ROWS = 20

/** The height a row keeps before its page loads: a [SearchRow] with a two-line snippet. */
private val SearchRowPlaceholderHeight = 111.dp

@Composable
private fun DateFilter.displayName(): String =
    when (this) {
        DateFilter.ANY -> stringResource(R.string.search_date_any)
        DateFilter.LAST_7_DAYS -> stringResource(R.string.search_date_7d)
        DateFilter.LAST_30_DAYS -> stringResource(R.string.search_date_30d)
        DateFilter.LAST_YEAR -> stringResource(R.string.search_date_year)
    }

/** One hit, laid out like an inbox row, with the matched words marked. */
@Composable
private fun SearchRow(
    item: SearchResultItem,
    query: String,
    richAvatars: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val message = item.message
    val colors = MaterialTheme.colorScheme
    val mark = SpanStyle(fontWeight = FontWeight.Bold, color = colors.primary, background = colors.primaryContainer)
    Row(
        modifier = modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        SenderAvatar(
            name = item.display.name,
            richAvatars = richAvatars,
            photoUri = item.display.photoUri,
            isKnownSender = item.display.isKnownSender,
            glyph = item.glyph,
        )
        Column(Modifier.weight(1f)) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = remember(item.display.name, query, mark) { highlight(item.display.name, query, mark) },
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f).alignByBaseline(),
                )
                Text(
                    text = RelativeTime.format(message.timestamp, rememberRelativeTimeStrings()),
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.onSurfaceVariant,
                    modifier = Modifier.alignByBaseline(),
                )
            }
            Text(
                // An MMS may have no text: MmsSnippet names photos and
                // pending or failed downloads.
                text =
                    MmsSnippet.overrideRes(message)?.let { AnnotatedString(stringResource(it)) }
                        ?: remember(message.body, query, mark) { highlight(previewText(snippetAround(message.body, query)), query, mark) },
                // The snippet reads in its own direction (GitHub #139).
                style = MaterialTheme.typography.bodyMedium.merge(MessageTextDirection.style),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                color = colors.onSurfaceVariant,
            )
            Row(
                modifier = Modifier.padding(top = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                CategoryBadge(category = message.category, sender = message.sender)
                if (item.matchedOnSenderOnly) {
                    // The body says nothing about the query - say out
                    // loud that the sender matched, so the row never
                    // looks like a false positive.
                    Text(
                        text = stringResource(R.string.search_sender_match, message.sender),
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

/** How far into a message a match may start before the snippet skips ahead to it. */
private const val SNIPPET_LEAD = 40

/** [body] from a few words before its first match, so a match deep in a long message shows. */
internal fun snippetAround(
    body: String,
    query: String,
): String {
    val match =
        SearchQueryFormat
            .tokens(query)
            .map { body.indexOf(it, ignoreCase = true) }
            .filter { it >= 0 }
            .minOrNull() ?: return body
    if (match <= SNIPPET_LEAD) return body
    // Start at a word; with no space to start at, start at the match itself.
    val space = body.indexOfAny(charArrayOf(' ', '\n'), startIndex = match - SNIPPET_LEAD / 2)
    val start = if (space in 0 until match) space + 1 else match
    return "\u2026" + body.substring(start)
}

/**
 * Marks with [mark] all case-insensitive occurrences of each query token
 * within [text] - token-based to mirror the FTS prefix matching.
 */
private fun highlight(
    text: String,
    query: String,
    mark: SpanStyle,
): AnnotatedString {
    val tokens = SearchQueryFormat.tokens(query)
    if (tokens.isEmpty()) return AnnotatedString(text)
    // Collect non-overlapping match ranges across all tokens, then emit.
    val marks = BooleanArray(text.length)
    for (token in tokens) {
        var start = 0
        while (start < text.length) {
            val index = text.indexOf(token, startIndex = start, ignoreCase = true)
            if (index < 0) break
            for (i in index until (index + token.length)) marks[i] = true
            start = index + token.length
        }
    }
    return buildAnnotatedString {
        var i = 0
        while (i < text.length) {
            val marked = marks[i]
            var end = i
            while (end < text.length && marks[end] == marked) end++
            if (marked) {
                pushStyle(mark)
                append(text.substring(i, end))
                pop()
            } else {
                append(text.substring(i, end))
            }
            i = end
        }
    }
}
