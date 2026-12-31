package app.clearsms.release

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.clearsms.BuildConfig
import app.clearsms.ui.common.UiPrefs
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/** The inbox's card about the app's own version. */
sealed interface ReleaseCard {
    data class Available(
        val version: String,
    ) : ReleaseCard

    data class Updated(
        val version: String,
    ) : ReleaseCard
}

data class ReleaseUiState(
    val checkDaily: Boolean = true,
    /** The newer version GitHub has, or null when this is the newest. */
    val newer: String? = null,
    val card: ReleaseCard? = null,
) {
    companion object {
        fun of(
            checkDaily: Boolean,
            latest: String?,
            hidden: String?,
            seenCode: Int,
            versionName: String,
            versionCode: Int,
        ): ReleaseUiState {
            val newer = latest?.takeIf { checkDaily && AppUpdate.isNewer(it, than = versionName) }
            val card =
                when {
                    newer != null && newer != hidden -> ReleaseCard.Available(newer)
                    seenCode < versionCode -> ReleaseCard.Updated(versionName)
                    else -> null
                }
            return ReleaseUiState(checkDaily, newer, card)
        }
    }
}

@HiltViewModel
class ReleaseViewModel
    @Inject
    constructor(
        private val prefs: UiPrefs,
    ) : ViewModel() {
        val uiState: StateFlow<ReleaseUiState> =
            combine(prefs.updateCheck, prefs.latestVersion, prefs.hiddenVersion, prefs.seenVersionCode) { check, latest, hidden, seen ->
                ReleaseUiState.of(check, latest, hidden, seen, BuildConfig.VERSION_NAME, BuildConfig.VERSION_CODE)
            }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ReleaseUiState())

        fun setCheckDaily(value: Boolean) {
            viewModelScope.launch { prefs.setUpdateCheck(value) }
        }

        /** Closes [card] for good; the next version brings its own. */
        fun close(card: ReleaseCard) {
            viewModelScope.launch {
                when (card) {
                    is ReleaseCard.Available -> prefs.setHiddenVersion(card.version)
                    is ReleaseCard.Updated -> prefs.setSeenVersionCode(BuildConfig.VERSION_CODE)
                }
            }
        }
    }
