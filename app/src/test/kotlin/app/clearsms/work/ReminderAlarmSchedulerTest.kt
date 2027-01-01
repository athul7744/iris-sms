package app.clearsms.work

import com.google.common.truth.Truth.assertThat
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.util.concurrent.TimeUnit

class ReminderAlarmSchedulerTest {
    private val day = TimeUnit.DAYS.toMillis(1)

    private val zone = ZoneId.of("Asia/Kolkata")
    private val due = LocalDate.of(2027, 1, 12)

    private fun at(
        date: LocalDate,
        hour: Int,
    ) = date
        .atTime(hour, 0)
        .atZone(zone)
        .toInstant()
        .toEpochMilli()

    @Test
    fun `without a time, the alarm fires on the morning of the day before`() {
        val now = at(due.minusDays(5), 20)
        assertThat(
            ReminderAlarmScheduler.triggerTimeFor(at(due, 0), now, zone = zone, createdAtMs = now),
        ).isEqualTo(at(due.minusDays(1), 9))
    }

    @Test
    fun `one that came after that morning gets the morning of the day itself`() {
        val evening = at(due.minusDays(1), 20)
        val dueDate = at(due, 0)
        assertThat(ReminderAlarmScheduler.triggerTimeFor(dueDate, evening, zone = zone, createdAtMs = evening)).isEqualTo(at(due, 9))
        // An older one has had its alarm, so a restart does not set a second.
        assertThat(ReminderAlarmScheduler.triggerTimeFor(dueDate, evening, zone = zone, createdAtMs = at(due.minusDays(9), 9))).isNull()
        assertThat(ReminderAlarmScheduler.triggerTimeFor(dueDate, at(due, 10), zone = zone, createdAtMs = at(due, 10))).isNull()
    }

    @Test
    fun `with a time, the alarm fires an hour before it`() {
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
