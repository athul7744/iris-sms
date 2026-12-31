package app.clearsms.ui.inbox

import androidx.paging.PagingSource
import androidx.paging.PagingSource.LoadResult
import androidx.paging.PagingState
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class InboxPaceTest {
    private class Rows : PagingSource<Int, Int>() {
        override fun getRefreshKey(state: PagingState<Int, Int>): Int? = null

        override suspend fun load(params: LoadParams<Int>): LoadResult<Int, Int> =
            if (invalid) LoadResult.Invalid() else LoadResult.Page(listOf(1), null, null)
    }

    private fun TestScope.pace(busy: Boolean) = InboxPace(MutableStateFlow(busy), backgroundScope) { currentTime }

    @Test
    fun `a change shows at once when nothing is importing`() =
        runTest {
            val rows = Rows()
            val paced = pace(busy = false).spaced(rows)
            rows.invalidate()
            assertThat(paced.invalid).isTrue()
        }

    @Test
    fun `during an import the list reloads once a second`() =
        runTest {
            val rows = Rows()
            val paced = pace(busy = true).spaced(rows)
            advanceTimeBy(300)
            rows.invalidate()
            advanceTimeBy(600)
            assertThat(paced.invalid).isFalse()
            advanceTimeBy(101)
            runCurrent()
            assertThat(paced.invalid).isTrue()
        }

    @Test
    fun `an out-of-date source waits, then serves no rows`() =
        runTest {
            val rows = Rows()
            val paced = pace(busy = true).spaced(rows)
            rows.invalidate()
            val result = paced.load(PagingSource.LoadParams.Refresh(null, 40, true))
            assertThat(result).isInstanceOf(LoadResult.Invalid::class.java)
            assertThat(currentTime).isEqualTo(InboxPace.INTERVAL_MS)
        }

    @Test
    fun `asking the inbox itself to reload is never held back`() =
        runTest {
            val rows = Rows()
            val paced = pace(busy = true).spaced(rows)
            paced.invalidate()
            assertThat(rows.invalid).isTrue()
        }

    @Test
    fun `spaced values skip to the newest and never lose the last`() =
        runTest {
            val source = MutableSharedFlow<Int>(extraBufferCapacity = 10)
            val seen = mutableListOf<Int>()
            backgroundScope.launch { pace(busy = true).spaced(source).collect { seen += it } }
            runCurrent()
            source.emit(1)
            runCurrent()
            source.emit(2)
            source.emit(3)
            runCurrent()
            assertThat(seen).containsExactly(1)
            advanceTimeBy(1_001)
            assertThat(seen).containsExactly(1, 3).inOrder()
        }
}
