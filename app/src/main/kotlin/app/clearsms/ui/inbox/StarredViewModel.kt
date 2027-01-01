package app.clearsms.ui.inbox

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.clearsms.data.db.MessageEntity
import app.clearsms.data.prefs.SettingsRepository
import app.clearsms.data.repository.MessageRepository
import app.clearsms.di.IoDispatcher
import app.clearsms.domain.categorizer.SenderIdLookup
import app.clearsms.domain.model.TimeFormat
import app.clearsms.sms.ContactsSource
import app.clearsms.ui.common.RelativeTime
import app.clearsms.ui.common.displayLocaleChanges
import app.clearsms.ui.components.SenderDisplay
import app.clearsms.ui.components.brandGlyphFor
import app.clearsms.ui.components.resolveSenderDisplay
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.runningFold
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject

data class StarredUiState(
    val items: List<InboxItem> = emptyList(),
    val richAvatars: Boolean = true,
    val loaded: Boolean = false,
)

/** Starred messages, newest first; a star can be removed, and put back with Undo. */
@HiltViewModel
class StarredViewModel
    @Inject
    constructor(
        @ApplicationContext private val context: Context,
        private val messageRepository: MessageRepository,
        private val senderIdLookup: SenderIdLookup,
        private val contactsSource: ContactsSource,
        settings: SettingsRepository,
        @IoDispatcher private val ioDispatcher: CoroutineDispatcher,
    ) : ViewModel() {
        private val displayCache = ConcurrentHashMap<String, SenderDisplay>()

        /** Ids of messages that just lost their star, one Undo snackbar each. */
        private val removedStars = Channel<Long>(Channel.BUFFERED)
        val removedStarFlow: Flow<Long> = removedStars.receiveAsFlow()

        val uiState: StateFlow<StarredUiState> =
            combine(
                messageRepository.observeStarred(),
                settings.showRichAvatars,
                // The rows hold ready-made time labels, so a change of
                // language or of the 12/24-hour setting makes them again.
                context.displayLocaleChanges().runningFold(0) { n, _ -> n + 1 },
                settings.timeFormat,
            ) { messages, richAvatars, _, timeFormat ->
                StarredUiState(
                    items = messages.map { it.toInboxItem(timeFormat) },
                    richAvatars = richAvatars,
                    loaded = true,
                )
            }.flowOn(ioDispatcher)
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), StarredUiState())

        fun removeStar(messageId: Long) {
            viewModelScope.launch(ioDispatcher) {
                messageRepository.setStarred(listOf(messageId), starred = false)
                removedStars.send(messageId)
            }
        }

        /** Undo: puts the star back on [messageId]. */
        fun restoreStar(messageId: Long) {
            viewModelScope.launch(ioDispatcher) {
                messageRepository.setStarred(listOf(messageId), starred = true)
            }
        }

        private fun MessageEntity.toInboxItem(timeFormat: TimeFormat): InboxItem {
            val display =
                displayCache.getOrPut(sender) {
                    resolveSenderDisplay(
                        sender = sender,
                        contactLookup = contactsSource::lookup,
                        directoryLookup = { senderIdLookup.lookup(it)?.name },
                    )
                }
            return InboxItem(
                message = this,
                display = display,
                glyph = brandGlyphFor(subCategory, display.name),
                timeLabel = RelativeTime.format(timestamp, RelativeTime.Strings.from(context, timeFormat)),
            )
        }
    }
