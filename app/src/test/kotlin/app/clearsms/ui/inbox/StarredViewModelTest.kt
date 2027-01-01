package app.clearsms.ui.inbox

import android.content.Context
import androidx.lifecycle.ViewModelStore
import androidx.test.core.app.ApplicationProvider
import app.clearsms.data.db.MessageEntity
import app.clearsms.domain.categorizer.SenderIdLookup
import app.clearsms.domain.model.Category
import app.clearsms.sms.ContactsSource
import app.clearsms.testing.FakeMessageRepository
import app.clearsms.testing.FakeSettingsRepository
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** The Starred screen: its rows, and a removed star that Undo puts back. */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class StarredViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val repository = FakeMessageRepository()
    private val store = ViewModelStore()

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
    }

    @After
    fun tearDown() {
        store.clear()
        Dispatchers.resetMain()
    }

    private fun viewModel(): StarredViewModel {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val vm =
            StarredViewModel(
                context = context,
                messageRepository = repository,
                senderIdLookup = SenderIdLookup { null },
                contactsSource = ContactsSource(context),
                settings = FakeSettingsRepository(),
                ioDispatcher = dispatcher,
            )
        store.put("starred", vm)
        return vm
    }

    private fun starred(id: Long) =
        MessageEntity(
            id = id,
            threadId = 10 + id,
            sender = "SYNTH$id",
            normalizedSender = "SYNTH$id",
            body = "synthetic body $id",
            timestamp = 1_000 * id,
            category = Category.PERSONAL,
            starred = true,
        )

    @Test
    fun `rows follow the stored stars, in their order`() =
        runTest(dispatcher) {
            val vm = viewModel()
            backgroundScope.launch { vm.uiState.collect {} }
            advanceUntilIdle()
            assertThat(vm.uiState.value.loaded).isTrue()
            assertThat(vm.uiState.value.items).isEmpty()

            repository.starred.value = listOf(starred(2), starred(1))
            advanceUntilIdle()

            val items = vm.uiState.value.items
            assertThat(items.map { it.message.id }).containsExactly(2L, 1L).inOrder()
            assertThat(items.first().timeLabel).isNotEmpty()
        }

    @Test
    fun `removing a star offers Undo, and Undo puts that star back`() =
        runTest(dispatcher) {
            val vm = viewModel()

            vm.removeStar(7)
            advanceUntilIdle()
            val removed = vm.removedStarFlow.first()
            assertThat(removed).isEqualTo(7L)

            vm.restoreStar(removed)
            advanceUntilIdle()
            assertThat(repository.starWrites).containsExactly(listOf(7L) to false, listOf(7L) to true).inOrder()
        }
}

/** Source contracts for the wiring a unit test cannot drive. */
class StarredWiringContractTest {
    private fun source(path: String) = java.io.File("src/main/kotlin/app/clearsms/$path").readText()

    @Test
    fun `the inbox's top bar always has the star, before search, and the selection bar does not`() {
        val inbox = source("ui/inbox/InboxScreen.kt")
        val star = inbox.indexOf("onClick = onOpenStarred,")
        assertThat(star).isGreaterThan(inbox.indexOf("SectionTopBar("))
        assertThat(star).isLessThan(inbox.indexOf("SearchSettingsActions(onSearch"))
        assertThat(inbox.lastIndexOf("onClick = onOpenStarred,")).isEqualTo(star)
    }

    @Test
    fun `a starred message opens in its conversation at that message`() {
        val route = source("ui/navigation/ClearSmsApp.kt").substringAfter("composable(Routes.STARRED) {").substringBefore("composable(")
        assertThat(route).contains("navController.navigate(Routes.conversation(threadId, messageId))")
    }
}
