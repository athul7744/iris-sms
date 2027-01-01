package app.clearsms.ui.settings

import android.os.Build
import androidx.annotation.StringRes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Chat
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.automirrored.outlined.Rule
import androidx.compose.material.icons.outlined.AccountBalance
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.AccountCircle
import androidx.compose.material.icons.outlined.Archive
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.AutoDelete
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.BugReport
import androidx.compose.material.icons.outlined.Call
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Contrast
import androidx.compose.material.icons.outlined.CurrencyExchange
import androidx.compose.material.icons.outlined.CurrencyRupee
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.DoNotTouch
import androidx.compose.material.icons.outlined.DoneAll
import androidx.compose.material.icons.outlined.Draw
import androidx.compose.material.icons.outlined.Event
import androidx.compose.material.icons.outlined.FilterList
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.FormatColorFill
import androidx.compose.material.icons.outlined.FormatSize
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.HourglassEmpty
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Inbox
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.LockClock
import androidx.compose.material.icons.outlined.LowPriority
import androidx.compose.material.icons.outlined.MarkChatUnread
import androidx.compose.material.icons.outlined.NewReleases
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.NotificationsOff
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.Pin
import androidx.compose.material.icons.outlined.PrivacyTip
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.SettingsBackupRestore
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.SmartButton
import androidx.compose.material.icons.outlined.Spellcheck
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material.icons.outlined.SwapVert
import androidx.compose.material.icons.outlined.SwipeLeft
import androidx.compose.material.icons.outlined.SwipeRight
import androidx.compose.material.icons.outlined.SystemUpdate
import androidx.compose.material.icons.outlined.TextFields
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material.icons.outlined.TouchApp
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.Update
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material.icons.outlined.Vibration
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.outlined.Wallpaper
import androidx.compose.ui.graphics.vector.ImageVector
import app.clearsms.R
import app.clearsms.domain.model.EnabledSections

/**
 * Settings sections in display order - enum declaration order IS the order
 * of the top-level Settings screen, so tests can assert the layout without
 * composing anything.
 *
 * Each section is either a SUB-SCREEN ([subScreen] true: the top-level
 * screen shows one entry that opens a screen listing the section's rows) or
 * a DIRECT entry ([subScreen] false: its one row sits on the top-level
 * screen itself; none does now). [group] titles the card the section sits
 * in, [hintRes] says in a few words what is inside.
 *
 * The enum names are the sub-screens' route segments and the search
 * targets: change a label, never a name.
 *
 * Icons are Material outlined glyphs, decorative beside the row's label and
 * rendered without a content description, so a screen reader announces the
 * row once.
 */
enum class SettingsSection(
    @StringRes val titleRes: Int,
    @StringRes val hintRes: Int,
    val icon: ImageVector,
    @StringRes val group: Int,
    val subScreen: Boolean = true,
) {
    APPEARANCE(
        R.string.settings_section_appearance,
        R.string.settings_section_appearance_hint,
        Icons.Outlined.Palette,
        R.string.settings_group_app,
    ),
    NOTIFICATIONS(
        R.string.settings_section_notification,
        R.string.settings_section_notification_hint,
        Icons.Outlined.Notifications,
        R.string.settings_group_app,
    ),
    PRIVACY(
        R.string.settings_section_privacy,
        R.string.settings_section_privacy_hint,
        Icons.Outlined.Lock,
        R.string.settings_group_app,
    ),
    INBOX(
        R.string.settings_section_inbox,
        R.string.settings_section_inbox_hint,
        Icons.Outlined.Inbox,
        R.string.settings_group_messages,
    ),
    MESSAGES(
        R.string.settings_section_messages,
        R.string.settings_section_messages_hint,
        Icons.AutoMirrored.Outlined.Chat,
        R.string.settings_group_messages,
    ),

    // The PIN-code glyph (a dotted code box), not a push pin.
    OTP(
        R.string.settings_section_otp,
        R.string.settings_section_otp_hint,
        Icons.Outlined.Pin,
        R.string.settings_group_messages,
    ),
    CLEANUP(
        R.string.settings_section_cleanup,
        R.string.settings_section_cleanup_hint,
        Icons.Outlined.DeleteOutline,
        R.string.settings_group_messages,
    ),
    FINANCE(
        R.string.settings_section_finance,
        R.string.settings_section_finance_hint,
        Icons.Outlined.AccountBalanceWallet,
        R.string.settings_group_money_due,
    ),

    // Due dates, so a calendar, not a second bell.
    ALERTS(
        R.string.settings_section_alerts,
        R.string.settings_section_alerts_hint,
        Icons.Outlined.Event,
        R.string.settings_group_money_due,
    ),
    RULES(
        R.string.settings_section_rules,
        R.string.settings_section_rules_hint,
        Icons.AutoMirrored.Outlined.Rule,
        R.string.settings_group_data,
    ),

    // The restore arrow rather than a cloud: backups stay in a local folder.
    BACKUP(
        R.string.settings_section_backup,
        R.string.settings_section_backup_hint,
        Icons.Outlined.SettingsBackupRestore,
        R.string.settings_group_data,
    ),
    ABOUT(
        R.string.settings_section_about,
        R.string.settings_section_about_hint,
        Icons.Outlined.Info,
        R.string.settings_group_data,
    ),
    ;

    /** The rows this section hosts, in display order. */
    val items: List<SettingsItem>
        get() = SettingsItem.entries.filter { it.section == this }
}

/**
 * Every settings row in display order - the single source of truth the
 * screens render (and the search filters). Every row lives on exactly one
 * screen, so it can neither be orphaned nor shown twice (pinned by
 * SettingsCatalogTest). [icon] leads the row, as [SettingsSection.icon]
 * leads a section.
 */
enum class SettingsItem(
    val section: SettingsSection,
    @StringRes val titleRes: Int,
    val icon: ImageVector,
) {
    THEME(SettingsSection.APPEARANCE, R.string.settings_theme, Icons.Outlined.Contrast),
    HEADING_FONT(SettingsSection.APPEARANCE, R.string.settings_heading_font, Icons.Outlined.TextFields),
    MESSAGE_TEXT_SIZE(SettingsSection.APPEARANCE, R.string.settings_message_text_size, Icons.Outlined.FormatSize),
    TIME_FORMAT(SettingsSection.APPEARANCE, R.string.settings_time_format, Icons.Outlined.Schedule),
    SHOW_RICH_AVATARS(SettingsSection.APPEARANCE, R.string.settings_show_rich_avatars, Icons.Outlined.AccountCircle),
    LOGO_BACKGROUND(SettingsSection.APPEARANCE, R.string.settings_logo_background, Icons.Outlined.FormatColorFill),
    DYNAMIC_COLOR(SettingsSection.APPEARANCE, R.string.settings_dynamic_color, Icons.Outlined.Wallpaper),
    NOTIFICATION_ACTIONS(SettingsSection.NOTIFICATIONS, R.string.settings_notification_actions, Icons.Outlined.SmartButton),
    TRANSACTION_NOTIFICATIONS(SettingsSection.NOTIFICATIONS, R.string.settings_transaction_notifications, Icons.Outlined.CurrencyRupee),

    // Escape hatch to Android's own notification settings for this app -
    // the only place per-channel sound/vibration/importance can be tuned.
    // An ACTION row, not a preference: nothing is stored or backed up.
    SYSTEM_NOTIFICATION_SETTINGS(SettingsSection.NOTIFICATIONS, R.string.settings_system_notifications, Icons.Outlined.Vibration),

    // Privacy (GitHub #192). Lock app first; the two rows that tune it next,
    // while it is on; then the balance lock, moved here from Finance so
    // every lock sits together. It keeps its own meaning: unlocking the app
    // never reveals balances.
    APP_LOCK(SettingsSection.PRIVACY, R.string.settings_app_lock, Icons.Outlined.Lock),
    APP_RELOCK_DELAY(SettingsSection.PRIVACY, R.string.settings_app_relock, Icons.Outlined.LockClock),
    HIDE_NOTIFICATION_TEXT(SettingsSection.PRIVACY, R.string.settings_hide_notification_text, Icons.Outlined.VisibilityOff),
    SHOW_BALANCE(SettingsSection.PRIVACY, R.string.settings_show_balance, Icons.Outlined.AccountBalance),
    SHOW_INBOX_TAB(SettingsSection.INBOX, R.string.settings_show_inbox_tab, Icons.Outlined.Inbox),
    DEFAULT_SCREEN(SettingsSection.INBOX, R.string.settings_default_screen, Icons.Outlined.Home),
    INBOX_PILL_ORDER(SettingsSection.INBOX, R.string.settings_pill_order, Icons.Outlined.LowPriority),
    INBOX_VISIBLE_PILLS(SettingsSection.INBOX, R.string.settings_inbox_visible_pills, Icons.Outlined.FilterList),
    INBOX_UNREAD_TOGGLE(SettingsSection.INBOX, R.string.settings_inbox_unread_toggle, Icons.Outlined.MarkChatUnread),
    SWIPE_RIGHT(SettingsSection.INBOX, R.string.settings_swipe_right, Icons.Outlined.SwipeRight),
    SWIPE_LEFT(SettingsSection.INBOX, R.string.settings_swipe_left, Icons.Outlined.SwipeLeft),
    SWIPE_DEAD_ZONE(SettingsSection.INBOX, R.string.settings_swipe_dead_zone, Icons.Outlined.DoNotTouch),
    SHOW_EXTRACTED_DETAILS(SettingsSection.MESSAGES, R.string.settings_show_transaction_details, Icons.AutoMirrored.Outlined.ReceiptLong),
    MESSAGE_SORT_ORDER(SettingsSection.MESSAGES, R.string.settings_message_sort_order, Icons.Outlined.SwapVert),
    SELECTION_ACTION_ORDER(SettingsSection.MESSAGES, R.string.settings_selection_action_order, Icons.Outlined.TouchApp),
    DIRECT_CALL(SettingsSection.MESSAGES, R.string.settings_direct_call, Icons.Outlined.Call),
    CONVERSATION_SHORTCUTS(SettingsSection.MESSAGES, R.string.settings_conversation_shortcuts, Icons.Outlined.Share),
    SIGNATURE(SettingsSection.MESSAGES, R.string.settings_signature, Icons.Outlined.Draw),
    MMS_SENDING(SettingsSection.MESSAGES, R.string.settings_mms_sending, Icons.Outlined.Image),
    STRIP_ACCENTS(SettingsSection.MESSAGES, R.string.settings_strip_accents, Icons.Outlined.Spellcheck),
    DELIVERY_REPORTS(SettingsSection.MESSAGES, R.string.settings_delivery_reports, Icons.Outlined.DoneAll),
    DELAYED_SEND(SettingsSection.MESSAGES, R.string.settings_delayed_send, Icons.Outlined.HourglassEmpty),
    DELAYED_SEND_DELAY(SettingsSection.MESSAGES, R.string.settings_delayed_send_delay, Icons.Outlined.Timer),
    OTP_AUTO_COPY(SettingsSection.OTP, R.string.settings_otp_auto_copy, Icons.Outlined.ContentCopy),
    OTP_AUTO_DELETE(SettingsSection.OTP, R.string.settings_otp_auto_delete, Icons.Outlined.AutoDelete),
    OTP_SIZE(SettingsSection.OTP, R.string.settings_otp_size, Icons.Outlined.FormatSize),
    CLEAR_OTP(SettingsSection.OTP, R.string.settings_clear_otp, Icons.Outlined.DeleteSweep),
    BLOCK_LIST(SettingsSection.CLEANUP, R.string.settings_block_list, Icons.Outlined.Block),

    // Muted senders: the quiet middle between normal delivery and blocking
    // (messages arrive, nothing notifies). Directly under the block list it
    // is the gentler sibling of.
    MUTED_SENDERS(SettingsSection.CLEANUP, R.string.settings_muted_senders, Icons.Outlined.NotificationsOff),
    ARCHIVED(SettingsSection.CLEANUP, R.string.settings_archived, Icons.Outlined.Archive),
    RECYCLE_BIN(SettingsSection.CLEANUP, R.string.settings_recycle_bin, Icons.Outlined.Delete),
    SHOW_FINANCE_TAB(SettingsSection.FINANCE, R.string.settings_show_finance_tab, Icons.Outlined.AccountBalanceWallet),
    DEFAULT_FINANCE_FILTER(SettingsSection.FINANCE, R.string.settings_default_finance_filter, Icons.Outlined.Home),
    FINANCE_PILL_ORDER(SettingsSection.FINANCE, R.string.settings_pill_order, Icons.Outlined.LowPriority),
    FINANCE_VISIBLE_PILLS(SettingsSection.FINANCE, R.string.settings_inbox_visible_pills, Icons.Outlined.FilterList),

    // Track cash (PR #191): opt-in hand-entered cash wallet, shown as one row
    // in Finance > Accounts. Off by default, so Finance is unchanged for
    // everyone who never turns it on.
    TRACK_CASH(SettingsSection.FINANCE, R.string.settings_track_cash, Icons.Outlined.Payments),

    // Currency override (issue #65): the safety net when detection from the
    // message / SIM is unreliable. Sits last in Finance - a rarely-touched
    // correction, not a daily control.
    FINANCE_CURRENCY(SettingsSection.FINANCE, R.string.settings_finance_currency, Icons.Outlined.CurrencyExchange),
    SHOW_ALERTS_TAB(SettingsSection.ALERTS, R.string.settings_show_alerts_tab, Icons.Outlined.Event),
    ALERTS_PILL_ORDER(SettingsSection.ALERTS, R.string.settings_pill_order, Icons.Outlined.LowPriority),
    ALERTS_VISIBLE_PILLS(SettingsSection.ALERTS, R.string.settings_inbox_visible_pills, Icons.Outlined.FilterList),
    MANAGE_RULES(SettingsSection.RULES, R.string.settings_manage_rules, Icons.AutoMirrored.Outlined.Rule),
    SORT_AGAIN(SettingsSection.RULES, R.string.settings_sort_again, Icons.Outlined.Refresh),
    BACKUP_NOW(SettingsSection.BACKUP, R.string.settings_backup_now, Icons.Outlined.Save),
    RESTORE(SettingsSection.BACKUP, R.string.settings_restore, Icons.Outlined.SettingsBackupRestore),
    BACKUP_SETTINGS(SettingsSection.BACKUP, R.string.settings_backup_settings, Icons.Outlined.Tune),
    RESTORE_SETTINGS(SettingsSection.BACKUP, R.string.settings_restore_settings, Icons.Outlined.SettingsBackupRestore),
    BACKUP_FREQUENCY(SettingsSection.BACKUP, R.string.settings_backup_frequency, Icons.Outlined.Update),
    BACKUP_LOCATION(SettingsSection.BACKUP, R.string.settings_backup_location, Icons.Outlined.Folder),
    VERSION(SettingsSection.ABOUT, R.string.settings_version, Icons.Outlined.NewReleases),
    WHATS_NEW(SettingsSection.ABOUT, R.string.settings_whats_new, Icons.Outlined.AutoAwesome),
    UPDATE_CHECK(SettingsSection.ABOUT, R.string.settings_update_check, Icons.Outlined.SystemUpdate),
    SOURCE_CODE(SettingsSection.ABOUT, R.string.settings_source_code, Icons.Outlined.Code),

    // In-app diagnostic log report (preview + share); an action row that
    // opens its own screen, nothing stored, nothing to back up.
    SHARE_LOGS(SettingsSection.ABOUT, R.string.settings_share_logs, Icons.Outlined.BugReport),

    // The no-cost way to help: opens the repository (the same URL as About's
    // Source code row) so the user can star it.
    STAR_ON_GITHUB(SettingsSection.ABOUT, R.string.settings_star_on_github, Icons.Outlined.StarBorder),
    PERMISSIONS(SettingsSection.ABOUT, R.string.settings_permissions, Icons.Outlined.VerifiedUser),
    PRIVACY_POLICY(SettingsSection.ABOUT, R.string.settings_privacy_policy, Icons.Outlined.PrivacyTip),
    LICENSES(SettingsSection.ABOUT, R.string.settings_licenses, Icons.Outlined.Description),
    ;

    /**
     * Whether this row is reached through a sub-screen (true) or sits on
     * the top-level Settings screen itself (false) - the fact a deep link
     * or search hit needs to pick its navigation target.
     */
    val nested: Boolean
        get() = section.subScreen
}

/** The rows that open a new card on their sub-screen, with the card's title, if it needs one. */
private val CARDS: Map<SettingsItem, Int?> =
    mapOf(
        SettingsItem.THEME to R.string.settings_theme,
        SettingsItem.HEADING_FONT to R.string.settings_heading_font,
        SettingsItem.MESSAGE_TEXT_SIZE to R.string.settings_group_messages,
        SettingsItem.SYSTEM_NOTIFICATION_SETTINGS to null,
        SettingsItem.HIDE_NOTIFICATION_TEXT to null,
        SettingsItem.INBOX_PILL_ORDER to R.string.settings_group_filters,
        SettingsItem.SWIPE_RIGHT to R.string.settings_group_swipes,
        SettingsItem.DIRECT_CALL to R.string.settings_group_calls,
        SettingsItem.SIGNATURE to R.string.settings_section_sending,
        SettingsItem.DELAYED_SEND to null,
        SettingsItem.CLEAR_OTP to null,
        SettingsItem.ARCHIVED to null,
        SettingsItem.FINANCE_PILL_ORDER to R.string.settings_group_filters,
        SettingsItem.TRACK_CASH to null,
        SettingsItem.ALERTS_PILL_ORDER to R.string.settings_group_filters,
        SettingsItem.BACKUP_NOW to R.string.settings_group_messages,
        SettingsItem.BACKUP_SETTINGS to R.string.settings_title,
        SettingsItem.BACKUP_FREQUENCY to R.string.settings_group_automatic,
        SettingsItem.STAR_ON_GITHUB to R.string.settings_section_support,
        SettingsItem.PERMISSIONS to null,
    )

/** Which card holds the row on its sub-screen; unchanged when a row before it is hidden. */
val SettingsItem.card: Int
    get() = CARDS.keys.count { it <= this }

/** The title above the row's card on its sub-screen, or null for none. */
val SettingsItem.cardTitle: Int?
    get() =
        CARDS.keys
            .filter { it <= this && it.section == section }
            .maxOrNull()
            ?.let(CARDS::get)

/**
 * The words that find the row besides its own title and hint: its page, its
 * card, and "OTP" for the codes, which the page no longer says.
 */
val SettingsItem.searchRes: List<Int>
    get() =
        listOfNotNull(
            section.titleRes,
            cardTitle,
            R.string.settings_search_otp.takeIf { section == SettingsSection.OTP },
        )

/**
 * What the settings screens have to render with, beyond the catalog itself:
 * what decides whether a row can do anything. All follow the same pattern -
 * a toggle row stays, the rows it gates disappear while it is off.
 */
data class SettingsVisibility(
    val sections: EnabledSections,
    /** "Delay before sending" - gates the "Sending delay" picker. */
    val delayedSendEnabled: Boolean,
    /** "Lock app" - gates "Lock again" and "Hide text in notifications". */
    val appLock: Boolean = true,
    val hideNotificationText: Boolean = false,
    /** "Logos and photos" - gates "Logo background". */
    val logos: Boolean = true,
    /** Cash is a tile of Money's Accounts page, and is reached nowhere else. */
    val accountsFilter: Boolean = true,
    /** Android offers the wallpaper's colours from version 12. */
    val wallpaperColors: Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S,
)

/**
 * The rows the settings screens render given the current toggles.
 *
 * A disabled Inbox/Money/Due section keeps ONLY its "Show … tab"
 * toggle - the remaining rows configure a screen that no longer exists, so
 * showing them would be noise (and the toggle staying visible is what lets
 * the user re-enable the section). "Start screen" sits with the Inbox but
 * is about every tab, so it stays too. The section's sub-screen therefore stays
 * listed and reachable, showing just that toggle: hiding the sub-screen
 * would strand a user who disabled the section from inside it.
 *
 * "Sending delay" is meaningless while "Delay before sending" is off, so it
 * is hidden the same way, and so is every other row that another choice
 * leaves with nothing to do. Every other row is untouched.
 */
fun visibleSettingsItems(visibility: SettingsVisibility): List<SettingsItem> =
    SettingsItem.entries.filter { item ->
        when (item.section) {
            SettingsSection.INBOX -> {
                visibility.sections.inbox || item in setOf(SettingsItem.SHOW_INBOX_TAB, SettingsItem.DEFAULT_SCREEN)
            }

            SettingsSection.FINANCE -> {
                item == SettingsItem.SHOW_FINANCE_TAB ||
                    (visibility.sections.finance && (item != SettingsItem.TRACK_CASH || visibility.accountsFilter))
            }

            SettingsSection.ALERTS -> {
                visibility.sections.alerts || item == SettingsItem.SHOW_ALERTS_TAB
            }

            // Show balance is about the Money tab's balances: it moved to
            // Privacy (#192) but still goes with that tab.
            SettingsSection.PRIVACY -> {
                when (item) {
                    SettingsItem.SHOW_BALANCE -> visibility.sections.finance
                    SettingsItem.APP_RELOCK_DELAY, SettingsItem.HIDE_NOTIFICATION_TEXT -> visibility.appLock
                    else -> true
                }
            }

            SettingsSection.APPEARANCE -> {
                when (item) {
                    SettingsItem.LOGO_BACKGROUND -> visibility.logos
                    SettingsItem.DYNAMIC_COLOR -> visibility.wallpaperColors
                    else -> true
                }
            }

            // Amounts come from the Money side, and hidden text has none to show.
            SettingsSection.NOTIFICATIONS -> {
                item != SettingsItem.TRANSACTION_NOTIFICATIONS ||
                    (visibility.sections.finance && !(visibility.appLock && visibility.hideNotificationText))
            }

            // The size is that of the code's notification and its card in the inbox.
            SettingsSection.OTP -> {
                item != SettingsItem.OTP_SIZE || visibility.sections.inbox
            }

            else -> {
                item != SettingsItem.DELAYED_SEND_DELAY || visibility.delayedSendEnabled
            }
        }
    }

/**
 * One entry of the top-level Settings screen, in display order: a section
 * that opens a sub-screen, or the single row of a direct-entry section
 * rendered in place. Derived from [SettingsSection] order, so the top-level
 * layout is a pure function of the catalog.
 */
sealed interface SettingsTopLevelEntry {
    val section: SettingsSection

    /** The decorative leading icon of this entry - the section's, by construction. */
    val icon: ImageVector
        get() = section.icon

    /** Opens the section's sub-screen. */
    data class SubScreen(
        override val section: SettingsSection,
    ) : SettingsTopLevelEntry

    /** The section's one row, rendered on the top-level screen itself. */
    data class Direct(
        override val section: SettingsSection,
        val item: SettingsItem,
    ) : SettingsTopLevelEntry
}

/** The top-level Settings screen's entries, in the order they are shown. */
fun settingsTopLevelEntries(): List<SettingsTopLevelEntry> =
    SettingsSection.entries.map { section ->
        if (section.subScreen) {
            SettingsTopLevelEntry.SubScreen(section)
        } else {
            SettingsTopLevelEntry.Direct(section, section.items.single())
        }
    }
