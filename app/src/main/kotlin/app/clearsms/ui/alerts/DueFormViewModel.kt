package app.clearsms.ui.alerts

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.clearsms.data.repository.DueDraft
import app.clearsms.data.repository.DueEditor
import app.clearsms.di.ApplicationScope
import app.clearsms.di.IoDispatcher
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalTime
import javax.inject.Inject

/** The "Add to Due" form of one message. */
@HiltViewModel
class DueFormViewModel
    @Inject
    constructor(
        private val editor: DueEditor,
        @IoDispatcher private val ioDispatcher: CoroutineDispatcher,
        @ApplicationScope private val appScope: CoroutineScope,
    ) : ViewModel() {
        private val state = MutableStateFlow<DueDraft?>(null)

        /** Null until the message has been read. */
        val draft: StateFlow<DueDraft?> = state.asStateFlow()

        fun load(messageId: Long) {
            if (state.value != null) return
            viewModelScope.launch(ioDispatcher) { state.value = editor.draft(messageId) ?: DueDraft() }
        }

        /** In the app's scope: the form closes at once, and this must still finish. */
        fun save(
            messageId: Long,
            title: String,
            date: LocalDate,
            time: LocalTime?,
            amount: Double?,
        ) {
            appScope.launch(ioDispatcher) { editor.save(messageId, title, date, time, amount) }
        }
    }
