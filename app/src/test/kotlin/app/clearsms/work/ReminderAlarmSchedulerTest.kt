package app.clearsms.work

import com.google.common.truth.Truth.assertThat
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.util.concurrent.TimeUnit

class ReminderAlarmSchedulerTest {
    private val day = TimeUnit.DAYS.toMillis(1)

    @Test
    fun `alarm fires one day before the due date`() {
        val now = 1_753_500_000_000L
        val dueDate = now + 5 * day
        assertThat(ReminderAlarmScheduler.triggerTimeFor(dueDate, now)).isEqualTo(dueDate - day)
    }

    @Test
    fun `no alarm when the due date is less than a day away`() {
        val now = 1_753_500_000_000L
        val dueDate = now + day / 2
        assertThat(ReminderAlarmScheduler.triggerTimeFor(dueDate, now)).isNull()
    }

    @Test
    fun `with a time, the alarm fires an hour before it`() {
        val zone = ZoneId.of("Asia/Kolkata")
        val day = LocalDate.of(2027, 1, 12)
        val dueDate = day.atStartOfDay(zone).toInstant().toEpochMilli()
        val time = LocalTime.of(10, 15)
        val morning =
            day
                .atTime(8, 0)
                .atZone(zone)
                .toInstant()
                .toEpochMilli()
        val late =
            day
                .atTime(9, 30)
                .atZone(zone)
                .toInstant()
                .toEpochMilli()

        assertThat(ReminderAlarmScheduler.triggerTimeFor(dueDate, morning, time, zone))
            .isEqualTo(
                day
                    .atTime(9, 15)
                    .atZone(zone)
                    .toInstant()
                    .toEpochMilli(),
            )
        assertThat(ReminderAlarmScheduler.triggerTimeFor(dueDate, late, time, zone)).isNull()
    }

    @Test
    fun `no alarm for past due dates`() {
        val now = 1_753_500_000_000L
        assertThat(ReminderAlarmScheduler.triggerTimeFor(now - day, now)).isNull()
    }
}
