package app.clearsms.domain.parser

import app.clearsms.domain.model.ReminderType
import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import org.junit.Test
import java.time.LocalDate

class BookingParserTest {
    private val parser = BookingParser()
    private val today = LocalDate.of(2027, 1, 4)

    private fun parse(
        body: String,
        sender: String = "VM-SAMPLE",
    ) = parser.parse(sender, body, today)

    private fun assertBooking(
        sender: String,
        body: String,
        date: LocalDate,
        label: String,
    ) {
        val booking = parse(body, sender)
        assertWithMessage(body).that(booking?.type).isEqualTo(ReminderType.TRAVEL)
        assertWithMessage(body).that(booking?.dueDate).isEqualTo(date)
        assertWithMessage(body).that(booking?.label).isEqualTo(label)
        // A booking is never something to pay.
        assertThat(booking?.totalDue).isNull()
    }

    @Test
    fun `bus tickets`() {
        assertBooking(
            "VM-TNSTC",
            "TNSTC Corporation:SETC , PNR NO.:T12345678 , From:HOSUR To MADURAI , Trip Code:2130HOSMDU , " +
                "Journey Date:12/01/2027 , Time:21:30 , Seat No.:12LB .Boarding at HOSUR BS",
            LocalDate.of(2027, 1, 12),
            "Bus \u00b7 HOSUR to Madurai \u00b7 dep 21:30",
        )
        assertBooking(
            "VM-SAMPLE",
            "Your bus ticket is booked. Hosur to Salem, From: Hosur To: Salem, DOJ: 12-Jan-2027, Dep: 09:15 PM, Seat: L5, " +
                "Operator: Greenline Travels, Boarding: Old Bus Stand",
            LocalDate.of(2027, 1, 12),
            "Bus \u00b7 Hosur to Salem \u00b7 dep 21:15",
        )
        assertBooking(
            "VM-GRNBUS-S",
            "Your bus ticket is booked. Bengaluru to Hampi, From: Bengaluru To: Hampi, DOJ: 08-Jan-2027, Dep: 09:15 PM, Seat: L5, " +
                "Operator: Greenline Travels, Boarding: Majestic",
            LocalDate.of(2027, 1, 8),
            "Bus \u00b7 Bengaluru to Hampi \u00b7 dep 21:15",
        )
    }

    @Test
    fun `trains and flights from a booking site`() {
        assertBooking(
            "VM-SAMPLE",
            "Ticket booked! PNR: 2233445566, Train 12345, NDLS-PNBE, DOJ: 09-02-2027, S4 22",
            LocalDate.of(2027, 2, 9),
            "Train 12345 \u00b7 NDLS to PNBE",
        )
        assertBooking(
            "VM-SAMPLE",
            "Your flight booking is confirmed. PNR: ZX9QW2, 6E 1234, BLR-DEL, 20 Jan 2027, 18:25",
            LocalDate.of(2027, 1, 20),
            "Flight 6E 1234 \u00b7 BLR to DEL \u00b7 dep 18:25",
        )
    }

    @Test
    fun `appointments`() {
        assertBooking(
            "VM-CLINIC",
            "Your appointment with Dr. Asha Verma at Sunrise Clinic is confirmed for 12 Jan 2027 at 10:30 AM.",
            LocalDate.of(2027, 1, 12),
            "Appointment \u00b7 Dr Asha Verma \u00b7 Sunrise Clinic \u00b7 10:30",
        )
        assertBooking(
            "VM-CLINIC",
            "Appointment confirmed. Consultation fee Rs.500.00 Dr. Verma from Sunrise Clinic, 10:30 on 12-01-27. Token 14",
            LocalDate.of(2027, 1, 12),
            "Appointment \u00b7 Dr Verma \u00b7 Sunrise Clinic \u00b7 10:30",
        )
        assertBooking(
            "VM-CLINIC",
            "Reminder: You have an appointment with Dr R Kumar on Tuesday, 12 January 2027 at 11:15 am at Lotus Hospital.",
            LocalDate.of(2027, 1, 12),
            "Appointment \u00b7 Dr R Kumar \u00b7 Lotus Hospital \u00b7 11:15",
        )
        assertBooking(
            "VM-CLINIC",
            "Dear Patient, your appointment has been successfully registered for 02-Feb.",
            LocalDate.of(2027, 2, 2),
            "Appointment",
        )
        assertBooking(
            "VM-CLINIC",
            "Reminder: your appointment at Sunrise Dental is scheduled for tomorrow at 4 PM.",
            today.plusDays(1),
            "Appointment \u00b7 Sunrise Dental \u00b7 16:00",
        )
    }

    @Test
    fun `passport visits, interviews and slots`() {
        assertBooking(
            "VM-SAMPLE",
            "Dear Applicant, appointment for ARN 20-0000000000 is confirmed at PSK Sampletown on 12/01/2027, Reporting Time: 10:15 AM. " +
                "Carry original documents. Appointment can be rescheduled or cancelled only three times.",
            LocalDate.of(2027, 1, 12),
            "Appointment \u00b7 PSK Sampletown \u00b7 10:15",
        )
        assertBooking(
            "VM-SAMPLE",
            "Passport Seva: ARN 20-0000000000, Appointment Date: 12/01/2027, Reporting Time: 10:15:00. Do not share your OTP with anyone.",
            LocalDate.of(2027, 1, 12),
            "Appointment \u00b7 10:15",
        )
        assertBooking(
            "VM-SAMPLE",
            "Dear SAMPLE NAME, appointment at\nPSK Sampletown \nBATCH 2 SEQ 4\n20-0000000000\nREISSUE Tatkaal\n" +
                "DT 12/01/27 Report at 10:15 AM\nFEE 1000 -PassportSP",
            LocalDate.of(2027, 1, 12),
            "Appointment \u00b7 PSK Sampletown \u00b7 10:15",
        )
        assertBooking(
            "VM-SAMPLE",
            "Your interview is scheduled on 12-Jan-2027 at 2:30 PM.",
            LocalDate.of(2027, 1, 12),
            "Appointment \u00b7 14:30",
        )
        assertBooking(
            "VM-SAMPLE",
            "Your slot is booked on 12 Jan 2027 at 4 PM.",
            LocalDate.of(2027, 1, 12),
            "Appointment \u00b7 16:00",
        )
        assertBooking(
            "VM-SAMPLE",
            "Your table for 4 is confirmed for 12 Jan 2027 at 8 PM.",
            LocalDate.of(2027, 1, 12),
            "Booking \u00b7 20:00",
        )
    }

    @Test
    fun `news about buses and trains is not a ticket`() {
        assertThat(parse("Bus strike scheduled for 12 Jan 2027. Plan ahead.")).isNull()
        assertThat(parse("Train services on NDLS-PNBE are affected, maintenance scheduled for 12 Jan 2027")).isNull()
        assertThat(parse("Your loan is approved. Fix an appointment before 12 Jan 2027 at 10:30 AM")).isNull()
    }

    @Test
    fun `films, hotels and cabs`() {
        assertBooking(
            "VM-SHOWS",
            "Your booking is confirmed. Booking ID: WXYZ123. Movie: Paper Boats (UA) at Galaxy Screens, Sat, 16 Jan 2027 07:15 PM. " +
                "Seats: GOLD-F12,F13",
            LocalDate.of(2027, 1, 16),
            "Booking \u00b7 Paper Boats \u00b7 Galaxy Screens \u00b7 19:15",
        )
        assertBooking(
            "VM-STAYS",
            "Your stay at Hotel Blue Lagoon is confirmed. Check-in: 12 Jan 2027, Check-out: 14 Jan 2027.",
            LocalDate.of(2027, 1, 12),
            "Hotel \u00b7 Hotel Blue Lagoon",
        )
        assertBooking(
            "VM-STAYS",
            "Dear guest, your reservation at Blue Lagoon Resort is confirmed from 12-Jan-27 to 14-Jan-27. Booking ID 5512",
            LocalDate.of(2027, 1, 12),
            "Hotel \u00b7 Blue Lagoon Resort",
        )
        assertBooking(
            "VM-CABS",
            "Your cab is booked for 12 Jan 2027 at 5:00 AM. Driver details will follow.",
            LocalDate.of(2027, 1, 12),
            "Cab \u00b7 dep 05:00",
        )
    }

    @Test
    fun `offers, codes, cancelled and moved bookings are not due`() {
        listOf(
            "Flat 20% off on bus tickets! Offer valid till 12 Jan 2027. Tickets confirmed instantly.",
            "Book your appointment with Dr. Verma on 12 Jan 2027 at 10:30 AM. Confirmed slots only.",
            "123456 is the OTP to confirm your bus ticket for 12 Jan 2027 at 21:30. Booked via Sample.",
            "Your bus ticket PNR T12345678 for DOJ: 12-01-2027 has been cancelled.",
            "Your appointment on 12 Jan 2027 at 10:30 AM is rescheduled to 14 Jan 2027 at 11 AM.",
            "Your appointment on 12 Jan 2027 at 10:30 AM has been cancelled. New slots can be booked online.",
            "Your bus ticket PNR T12345678 for DOJ: 12 May 2027 has been cancelled.",
            "Scheduled maintenance on 12 Jan 2027 at 10 PM. Passport Seva will be down.",
            "Rs 850 debited at a bus counter on 12 Jan 2027 10:30, booking no 77.",
        ).forEach { assertWithMessage(it).that(parse(it)).isNull() }
    }

    @Test
    fun `a past date, or a day with no year that has just gone, is not due`() {
        assertThat(parse("Your appointment at Sunrise Clinic was scheduled for 02 Jan 2027 at 10:30 AM.")).isNull()
        assertThat(parse("Your appointment at Sunrise Clinic is confirmed for 02 Jan at 10:30 AM.")).isNull()
        assertThat(parse("Your appointment at Sunrise Clinic is confirmed for 04 Jan at 10:30 AM.")?.dueDate).isEqualTo(today)
    }

    @Test
    fun `the day a ticket was bought or its check-in opens is not the journey`() {
        assertThat(parse("Bus ticket no 778899 booked on 05 Jan 2027 10:30. Have a nice trip.")).isNull()
        assertThat(parse("Your flight PNR ZX9QW2 is confirmed. Web check-in opens on 10 Jan 2027 18:00.")).isNull()
        assertThat(
            parse("Bus ticket no 778899. Booking date: 05-01-2027. Journey date: 12-01-2027")?.dueDate,
        ).isEqualTo(LocalDate.of(2027, 1, 12))
    }

    @Test
    fun `two kinds in one message, a person, or no date say nothing`() {
        assertThat(parse("Your flight and hotel are confirmed for 12 Jan 2027.")).isNull()
        assertThat(parse("Bus tickets booked for 12 Jan 2027 at 21:30, see you there", sender = "+910000000000")).isNull()
        assertThat(parse("Your bus ticket no 778899 is confirmed.")).isNull()
        assertThat(parse("Your savings account statement is confirmed for 12 Jan 2027.")).isNull()
    }

    @Test
    fun `a time after a day is never its year`() {
        val booking = parse("Your cab is confirmed for 12 Jan 10:30 from the main gate.")
        assertThat(booking?.dueDate).isEqualTo(LocalDate.of(2027, 1, 12))
        assertThat(parse("Your cab is confirmed for 12 Jan 10 AM.")?.dueDate).isEqualTo(LocalDate.of(2027, 1, 12))
    }
}
