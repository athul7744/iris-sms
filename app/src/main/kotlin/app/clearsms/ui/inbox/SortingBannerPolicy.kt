package app.clearsms.ui.inbox

import androidx.work.WorkInfo
import app.clearsms.work.RecategorizeWorker

/** Progress of a re-sort, shown in the inbox banner. */
data class SortingBanner(
    val processed: Int,
    val total: Int,
    /** The app started it after an update, so the banner says why. */
    val auto: Boolean = true,
)

/**
 * Maps the re-sort's WorkManager state to the inbox banner. The banner shows
 * for a sort the user started and for the automatic one after an update
 * ([RecategorizeWorker.TAG_AUTO]), and disappears the moment the run finishes
 * (any terminal state).
 */
object SortingBannerPolicy {
    fun select(infos: List<WorkInfo>): SortingBanner? {
        val active = infos.firstOrNull { !it.state.isFinished } ?: return null
        return SortingBanner(
            processed = active.progress.getInt(RecategorizeWorker.PROGRESS_PROCESSED, 0),
            total = active.progress.getInt(RecategorizeWorker.PROGRESS_TOTAL, 0),
            auto = RecategorizeWorker.TAG_AUTO in active.tags,
        )
    }
}

/**
 * The inbox's stacked top-banner slots in their PINNED top-to-bottom order.
 *
 * Precedence (most important first): the OTP banner is the reason the user
 * opened the app right now and must be the first thing under the app bar;
 * the default-SMS banner is the app's core-functionality warning; the
 * paused app lock (Lock app on, but the phone has no screen lock - GitHub
 * #192) is a privacy setting that is not doing what the user asked; the
 * contacts and notifications nudges are lesser permission asks; news of the app's own
 * versions follows them; the sorting banner is pure
 * progress information and always yields to anything actionable. The order
 * is consumed by the inbox screen and pinned by a test - reordering the
 * enum IS the way to change the on-screen order.
 */
enum class InboxBannerSlot {
    OTP,
    DEFAULT_SMS,
    APP_LOCK_PAUSED,
    CONTACTS_PERMISSION,
    NOTIFICATIONS,
    RELEASE,
    SORTING,
}

/** Which top banners the inbox list shows, in the pinned order of [InboxBannerSlot]. */
object InboxBanners {
    fun shown(
        otp: Boolean,
        defaultSms: Boolean,
        contactsPermission: Boolean,
        sorting: Boolean,
        appLockPaused: Boolean = false,
        notifications: Boolean = false,
        release: Boolean = false,
    ): List<InboxBannerSlot> =
        InboxBannerSlot.entries.filter { slot ->
            when (slot) {
                InboxBannerSlot.OTP -> otp
                InboxBannerSlot.DEFAULT_SMS -> defaultSms
                InboxBannerSlot.APP_LOCK_PAUSED -> appLockPaused
                InboxBannerSlot.CONTACTS_PERMISSION -> contactsPermission
                InboxBannerSlot.NOTIFICATIONS -> notifications
                InboxBannerSlot.RELEASE -> release
                InboxBannerSlot.SORTING -> sorting
            }
        }
}
