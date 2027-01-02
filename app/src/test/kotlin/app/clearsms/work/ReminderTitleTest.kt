package app.clearsms.work

import app.clearsms.data.db.ReminderEntity
import app.clearsms.domain.model.ReminderType
import app.clearsms.domain.parser.DueKind
import com.google.common.truth.Truth.assertThat
import org.junit.Test

class ReminderTitleTest {
    private fun reminder(
        type: ReminderType = ReminderType.OTHER,
        bank: String? = null,
        label: String? = null,
    ) = ReminderEntity(type = type, dueDate = 0L, bankName = bank, label = label, rawSmsId = 1L, createdAt = 0L)

    @Test
    fun `a date that is no bill rings with its own title`() {
        assertThat(reminder(label = "Water supply will be shut").goesByItsTitle(DueKind.OTHER_DATE)).isTrue()
        assertThat(reminder(bank = "Sample School", label = "PTM").goesByItsTitle(DueKind.OTHER_DATE)).isTrue()
    }

    @Test
    fun `a bill names who to pay, or else what it is for`() {
        assertThat(reminder(bank = "Sample Power", label = "Sample Power bill").goesByItsTitle(DueKind.BILL)).isFalse()
        assertThat(reminder(label = "Maintenance").goesByItsTitle(DueKind.BILL)).isTrue()
        assertThat(reminder().goesByItsTitle(DueKind.BILL)).isFalse()
    }

    @Test
    fun `a trip and a parcel keep their own wording`() {
        assertThat(reminder(ReminderType.TRAVEL, label = "Train 12345").goesByItsTitle(DueKind.TRAIN)).isFalse()
        assertThat(reminder(ReminderType.DELIVERY, label = "60000218845").goesByItsTitle(DueKind.DELIVERY)).isFalse()
    }
}
