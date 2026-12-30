package app.clearsms.ui.components

import com.google.common.truth.Truth.assertThat
import org.junit.Test
import java.time.Instant
import java.time.ZoneId

class SchedulePickerTodayTest {
    @Test
    fun `just after midnight in India the picker opens on the new day`() {
        // 00:30 on the 31st in India is still the 30th in UTC.
        val now = Instant.parse("2026-12-30T19:00:00Z").toEpochMilli()
        assertThat(Instant.ofEpochMilli(todayAsPickerDate(now, ZoneId.of("Asia/Kolkata"))))
            .isEqualTo(Instant.parse("2026-12-31T00:00:00Z"))
        assertThat(Instant.ofEpochMilli(todayAsPickerDate(now, ZoneId.of("America/New_York"))))
            .isEqualTo(Instant.parse("2026-12-30T00:00:00Z"))
    }
}
