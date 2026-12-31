package app.clearsms.ui.inbox

import androidx.paging.PagingSource
import androidx.paging.PagingState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.transform
import kotlinx.coroutines.launch

/**
 * How often the inbox may reload. An import or a re-sort saves messages many
 * times a second and every save reloads the list, which made it stick while
 * scrolling. While [busy], it reloads once in [INTERVAL_MS]; at any other time
 * a change shows at once.
 */
class InboxPace(
    private val busy: StateFlow<Boolean>,
    private val scope: CoroutineScope,
    private val now: () -> Long,
) {
    /** [flow]'s newest value, spaced out while [busy]. The last one always arrives. */
    fun <T> spaced(flow: Flow<T>): Flow<T> =
        flow.conflate().transform {
            emit(it)
            if (busy.value) delay(INTERVAL_MS)
        }

    /** [source], reporting itself out of date no sooner than the pace allows. */
    fun <T : Any> spaced(source: PagingSource<Int, T>): PagingSource<Int, T> = Paced(source, now())

    private inner class Paced<T : Any>(
        private val source: PagingSource<Int, T>,
        private val startedAt: Long,
    ) : PagingSource<Int, T>() {
        override val jumpingSupported get() = source.jumpingSupported
        override val keyReuseSupported get() = source.keyReuseSupported

        init {
            source.registerInvalidatedCallback {
                val wait = remaining()
                if (wait == 0L) {
                    invalidate()
                } else {
                    scope.launch {
                        delay(wait)
                        invalidate()
                    }
                }
            }
            registerInvalidatedCallback(source::invalidate)
        }

        override fun getRefreshKey(state: PagingState<Int, T>): Int? = source.getRefreshKey(state)

        override suspend fun load(params: LoadParams<Int>): LoadResult<Int, T> {
            val result = source.load(params)
            // An out-of-date source serves nothing more: rows from two
            // versions of the list must never mix. The loaded rows stay.
            if (result is LoadResult.Invalid) delay(remaining())
            return result
        }

        private fun remaining(): Long = if (busy.value) (startedAt + INTERVAL_MS - now()).coerceIn(0, INTERVAL_MS) else 0
    }

    companion object {
        const val INTERVAL_MS = 1_000L
    }
}
