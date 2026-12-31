package app.clearsms.ui.common

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import app.clearsms.di.UiSettingsDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

/** How often the local backup worker runs. */
enum class BackupFrequency {
    OFF,
    DAILY,
    WEEKLY,
}

/**
 * UI-owned preferences that sit outside the core settings contract:
 * dynamic color, delivery reports, accent stripping, backup frequency and
 * the disabled-rule parking lot.
 */
@Singleton
class UiPrefs
    @Inject
    constructor(
        @UiSettingsDataStore private val dataStore: DataStore<Preferences>,
    ) {
        val dynamicColor: Flow<Boolean> = dataStore.data.map { it[KEY_DYNAMIC_COLOR] ?: false }

        suspend fun setDynamicColor(value: Boolean) {
            dataStore.edit { it[KEY_DYNAMIC_COLOR] = value }
        }

        val deliveryReports: Flow<Boolean> = dataStore.data.map { it[KEY_DELIVERY_REPORTS] ?: false }

        suspend fun setDeliveryReports(value: Boolean) {
            dataStore.edit { it[KEY_DELIVERY_REPORTS] = value }
        }

        /**
         * Auto strip accents on send (GitHub #17): when ON, an outgoing SMS
         * body has its accented letters folded to plain GSM-7 twins (č->c)
         * IF AND ONLY IF that reduces the billable segment count - one
         * diacritic otherwise flips the whole message from GSM-7 (160
         * chars) to UCS-2 (70/67). Default OFF: silently rewriting what the
         * user typed is opt-in (the reporter's ask); the compose bar's
         * per-message é→e button covers everyone else. Lives beside
         * [deliveryReports] - the other send-behaviour preference - and
         * like it sits outside the settings backup by construction (this
         * DataStore is not the backed-up settings store).
         */
        val stripAccents: Flow<Boolean> = dataStore.data.map { it[KEY_STRIP_ACCENTS] ?: false }

        suspend fun setStripAccents(value: Boolean) {
            dataStore.edit { it[KEY_STRIP_ACCENTS] = value }
        }

        /** Whether the app looks for a newer release once a day. */
        val updateCheck: Flow<Boolean> = dataStore.data.map { it[KEY_UPDATE_CHECK] ?: true }

        suspend fun setUpdateCheck(value: Boolean) {
            dataStore.edit { it[KEY_UPDATE_CHECK] = value }
        }

        /** The newest release GitHub named, null before the first check. */
        val latestVersion: Flow<String?> = dataStore.data.map { it[KEY_LATEST_VERSION] }

        suspend fun setLatestVersion(value: String) {
            dataStore.edit { it[KEY_LATEST_VERSION] = value }
        }

        /** The release whose card the user closed. */
        val hiddenVersion: Flow<String?> = dataStore.data.map { it[KEY_HIDDEN_VERSION] }

        suspend fun setHiddenVersion(value: String) {
            dataStore.edit { it[KEY_HIDDEN_VERSION] = value }
        }

        /** The version whose What's new the user has seen or closed; setup counts as seen. */
        val seenVersionCode: Flow<Int> = dataStore.data.map { it[KEY_SEEN_VERSION_CODE] ?: 0 }

        suspend fun setSeenVersionCode(value: Int) {
            dataStore.edit { it[KEY_SEEN_VERSION_CODE] = value }
        }

        val backupFrequency: Flow<BackupFrequency> =
            dataStore.data.map { prefs ->
                prefs[KEY_BACKUP_FREQUENCY]?.let { name ->
                    BackupFrequency.entries.firstOrNull { it.name == name }
                } ?: BackupFrequency.OFF
            }

        suspend fun setBackupFrequency(value: BackupFrequency) {
            dataStore.edit { it[KEY_BACKUP_FREQUENCY] = value.name }
        }

        /**
         * SAF tree uri of the user-chosen automatic-backup directory (a
         * persistable-permission grant taken at pick time), null until the
         * user has picked one. DAILY/WEEKLY only activate once this is set.
         */
        val backupDirectoryUri: Flow<String?> = dataStore.data.map { it[KEY_BACKUP_DIRECTORY_URI] }

        suspend fun setBackupDirectoryUri(value: String?) {
            dataStore.edit { prefs ->
                if (value == null) prefs.remove(KEY_BACKUP_DIRECTORY_URI) else prefs[KEY_BACKUP_DIRECTORY_URI] = value
            }
        }

        /**
         * Raised by the backup worker when the chosen directory is gone or
         * its permission was revoked; surfaced as a warning in Settings (the
         * fix - re-picking the directory - lives there) and cleared on the
         * next successful run or re-pick.
         */
        val backupDirectoryError: Flow<Boolean> = dataStore.data.map { it[KEY_BACKUP_DIRECTORY_ERROR] ?: false }

        suspend fun setBackupDirectoryError(value: Boolean) {
            dataStore.edit { it[KEY_BACKUP_DIRECTORY_ERROR] = value }
        }

        /** Wall-clock time of the last successful automatic backup (WEEKLY throttle). */
        val lastAutoBackupMs: Flow<Long> = dataStore.data.map { it[KEY_LAST_AUTO_BACKUP_MS] ?: 0L }

        suspend fun setLastAutoBackupMs(value: Long) {
            dataStore.edit { it[KEY_LAST_AUTO_BACKUP_MS] = value }
        }

        /**
         * Rules the user disabled, stored as "source|definitionJson" entries. A
         * disabled rule is removed from the database (so the engine skips it)
         * and parked here until re-enabled.
         */
        val disabledRules: Flow<Set<String>> = dataStore.data.map { it[KEY_DISABLED_RULES] ?: emptySet() }

        suspend fun addDisabledRule(entry: String) {
            dataStore.edit { prefs ->
                prefs[KEY_DISABLED_RULES] = (prefs[KEY_DISABLED_RULES] ?: emptySet()) + entry
            }
        }

        suspend fun removeDisabledRule(entry: String) {
            dataStore.edit { prefs ->
                prefs[KEY_DISABLED_RULES] = (prefs[KEY_DISABLED_RULES] ?: emptySet()) - entry
            }
        }

        private companion object {
            val KEY_DYNAMIC_COLOR = booleanPreferencesKey("dynamic_color")
            val KEY_DELIVERY_REPORTS = booleanPreferencesKey("delivery_reports")
            val KEY_UPDATE_CHECK = booleanPreferencesKey("update_check")
            val KEY_LATEST_VERSION = stringPreferencesKey("latest_version")
            val KEY_HIDDEN_VERSION = stringPreferencesKey("hidden_version")
            val KEY_SEEN_VERSION_CODE = intPreferencesKey("seen_version_code")
            val KEY_STRIP_ACCENTS = booleanPreferencesKey("strip_accents")
            val KEY_BACKUP_FREQUENCY = stringPreferencesKey("backup_frequency")
            val KEY_BACKUP_DIRECTORY_URI = stringPreferencesKey("backup_directory_uri")
            val KEY_BACKUP_DIRECTORY_ERROR = booleanPreferencesKey("backup_directory_error")
            val KEY_LAST_AUTO_BACKUP_MS = longPreferencesKey("last_auto_backup_ms")

            // "blocked_senders" once lived here as the Settings dialog's
            // mirror; the blocklist moved to SettingsRepository (backed up,
            // single authority) - SenderBlocker.reconcileLegacy drains the
            // old key on app start.
            val KEY_DISABLED_RULES = stringSetPreferencesKey("disabled_rules")
        }
    }
