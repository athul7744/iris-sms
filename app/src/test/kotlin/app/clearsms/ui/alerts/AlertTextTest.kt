package app.clearsms.ui.alerts

import app.clearsms.data.db.ReminderEntity
import app.clearsms.domain.model.ReminderType
import com.google.common.truth.Truth.assertThat
import org.junit.Test

class AlertTextTest {
    private fun text(
        type: ReminderType,
        typeName: String,
        label: String? = null,
        from: String? = null,
        last4: String? = null,
    ) = alertText(
        ReminderEntity(type = type, label = label, bankName = from, accountLast4 = last4, rawSmsId = 1, createdAt = 1),
        typeName,
    )

    @Test
    fun `a journey is titled by its train and the rest goes below`() {
        assertThat(text(ReminderType.TRAVEL, "Train", "Train 12345 \u00b7 DNR-BXR \u00b7 dep 11:58"))
            .isEqualTo(AlertText("Train 12345", detail = "DNR-BXR, dep 11:58"))
        // The kind is named in the app's language, whatever the stored label says.
        assertThat(text(ReminderType.TRAVEL, "Zug", "Train 12345")).isEqualTo(AlertText("Zug 12345"))
        assertThat(text(ReminderType.TRAVEL, "Termin", "Appointment \u00b7 Dr Verma \u00b7 10:30"))
            .isEqualTo(AlertText("Termin", detail = "Dr Verma, 10:30"))
        assertThat(text(ReminderType.TRAVEL, "Travel", "DEL-BOM")).isEqualTo(AlertText("Travel", detail = "DEL-BOM"))
        assertThat(text(ReminderType.TRAVEL, "Travel")).isEqualTo(AlertText("Travel"))
    }

    @Test
    fun `a parcel is titled by its sender and keeps its reference`() {
        assertThat(text(ReminderType.DELIVERY, "Delivery", "69402218", "Parcelo"))
            .isEqualTo(AlertText("Parcelo", type = "Delivery", reference = "69402218"))
        assertThat(text(ReminderType.DELIVERY, "Delivery")).isEqualTo(AlertText("Delivery"))
    }

    @Test
    fun `a bill never repeats its title below`() {
        assertThat(text(ReminderType.OTHER, "Bill", "Electricity bill", "City Power"))
            .isEqualTo(AlertText("Electricity bill", detail = "City Power"))
        assertThat(text(ReminderType.CREDIT_CARD, "Credit card bill", null, "Northbank", "0446"))
            .isEqualTo(AlertText("Credit card bill", detail = "Northbank", last4 = "0446"))
        assertThat(text(ReminderType.DEPOSIT, "Deposit", "RD xx4321", "Northbank", "4321"))
            .isEqualTo(AlertText("RD xx4321", type = "Deposit", detail = "Northbank"))
    }
}
