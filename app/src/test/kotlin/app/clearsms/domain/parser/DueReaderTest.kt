package app.clearsms.domain.parser

import app.clearsms.domain.model.ReminderType
import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import org.junit.Test
import java.time.LocalTime

class DueReaderTest {
    private fun travel(
        label: String?,
        body: String?,
        sender: String = "VM-SAMPLE",
    ) = DueReader.read(ReminderType.TRAVEL, label, sender = sender, body = body)

    private fun parcel(body: String) = DueReader.read(ReminderType.DELIVERY, "AWB12345", sender = "VM-SAMPLE", body = body).details

    @Test
    fun `a train ticket gives its coach, berths and masked PNR`() {
        val info =
            travel(
                "Train 12345 \u00b7 DNR-BXR \u00b7 dep 11:58",
                "PNR:6198765432,TRN:12345,DOJ:15-08-26,3A,DNR-BXR,DP:11:58,Boarding at DNR only,\n" +
                    "ASHA VERMA+1,B4 27,B4 26,\nFare:1040,C Fee:23.6+PG\n-IRCTC",
                "VM-IRCTC",
            )
        assertThat(info).isEqualTo(
            DueInfo(
                DueKind.TRAIN,
                DueDetails(
                    from = "DNR",
                    to = "BXR",
                    time = LocalTime.of(11, 58),
                    vehicle = "12345",
                    coach = "B4",
                    seat = "27, 26",
                    pnrTail = "5432",
                    boarding = "DNR",
                ),
            ),
        )
    }

    @Test
    fun `the compact ticket keeps each coach with its berth, and skips passengers with none`() {
        val details =
            travel(
                "Train 22345 \u00b7 BXR to AY",
                "PNR-1234567890\nTrn:22345\nDt:24-08-26\nFrm BXR to AY\nCls:CC\nP1-C6,74\nP2-C6,9\nP3-C5,72\nP4-CNF\n" +
                    "For Enquiry/Complaint/Assistance,please dial 139 IR-CRIS",
            ).details
        assertThat(details.from to details.to).isEqualTo("BXR" to "AY")
        assertThat(details.coach).isNull()
        assertThat(details.seat).isEqualTo("C6 74, C6 9, C5 72")
        assertThat(details.time).isNull()

        val waiting = travel("Train 22345", "PNR-1234567890\nTrn:22345\nFrm BXR to AY\nCls:SL\nP1-WL,12\nP2-RAC,22").details
        assertThat(waiting.seat).isNull()
    }

    @Test
    fun `a flight reads its number, route and time in every form airlines use`() {
        val indigo =
            travel(
                "Flight 6E 1234 \u00b7 PAT-BLR(T1) \u00b7 dep 1830",
                "IndiGo: Dear flyer, your IndiGo PNR is HQBRXE - 6E 1234, 12Aug,PAT-BLR(T1) 1830",
            )
        assertThat(indigo.kind).isEqualTo(DueKind.FLIGHT)
        assertThat(indigo.details)
            .isEqualTo(DueDetails(from = "PAT", to = "BLR(T1)", time = LocalTime.of(18, 30), vehicle = "6E 1234", pnrTail = "BRXE"))

        // No flight number in the label: the sender says it is an airline.
        val route = travel("DEL-BOM \u00b7 dep 18.25", "Your booking is confirmed. PNR AB1CD2, DEL-BOM, 15 Aug 26, 18.25 dep.", "VM-AIRIND")
        assertThat(route.kind).isEqualTo(DueKind.FLIGHT)
        assertThat(route.details.time).isEqualTo(LocalTime.of(18, 25))
        assertThat(route.details.vehicle).isNull()
    }

    @Test
    fun `two routes or two flights in one message name neither`() {
        val details = travel("Flight", "Flight 6E 1234 BLR-DEL and flight 6E 4321 DEL-BLR. PNR ZX9QW2").details
        assertThat(details.vehicle).isNull()
        assertThat(details.from).isNull()
    }

    @Test
    fun `a bus ticket gives its operator, seat and boarding point`() {
        val details =
            travel(
                "Bus \u00b7 Hosur to Salem \u00b7 dep 21:15",
                "Your bus ticket is booked. From: Hosur To: Salem, DOJ: 12-Jan-2027, Dep: 09:15 PM, Seat: L5, L6, " +
                    "Operator: Greenline Travels, Boarding: Old Bus Stand, PNR: T12345678",
            ).details
        assertThat(details).isEqualTo(
            DueDetails(
                from = "Hosur",
                to = "Salem",
                time = LocalTime.of(21, 15),
                seat = "L5, L6",
                pnrTail = "5678",
                operator = "Greenline Travels",
                boarding = "Old Bus Stand",
            ),
        )
        assertThat(
            travel(
                "Bus",
                "PNR:J123456789, FROM: BENGALURU, TO: CHENNAI, DOJ: 12/01/2027 DEP TIME 21:30 " +
                    "SEAT NO(S): 12,13 BOARDING: MAIN BS",
            ).details,
        ).isEqualTo(
            DueDetails(
                from = "Bengaluru",
                to = "Chennai",
                time = LocalTime.of(21, 30),
                seat = "12,13",
                pnrTail = "6789",
                boarding = "MAIN BS",
            ),
        )
    }

    @Test
    fun `an appointment gives who, where and when`() {
        val info =
            travel(
                "Appointment \u00b7 Dr Asha Verma \u00b7 Sunrise Clinic \u00b7 10:30",
                "Your appointment with Dr. Asha Verma at Sunrise Clinic is confirmed for 12 Jan 2027 at 10:30 AM.",
            )
        assertThat(info).isEqualTo(
            DueInfo(
                DueKind.APPOINTMENT,
                DueDetails(time = LocalTime.of(10, 30), person = "Dr Asha Verma", place = "Sunrise Clinic"),
            ),
        )
    }

    @Test
    fun `a parcel stands only where the message puts it`() {
        mapOf(
            "Your order 12345 has been placed." to DeliveryStep.ORDERED,
            "Your parcel AWB12345 has been shipped via Swiftship." to DeliveryStep.SHIPPED,
            "Shipped: your order 12345 is on the way" to DeliveryStep.SHIPPED,
            "Your parcel has been shipped. It will be out for delivery on 12 Jan." to DeliveryStep.SHIPPED,
            "Your parcel AWB12345 is out for delivery today" to DeliveryStep.OUT_FOR_DELIVERY,
            "Your parcel AWB12345 was delivered today" to DeliveryStep.DELIVERED,
            "Your parcel AWB12345 will be delivered by 12-01-2027" to null,
            "Your parcel is out for delivery but we could not deliver it" to null,
            "Undelivered: your parcel AWB12345" to null,
            "Expected delivery by 12-Jan-27" to null,
        ).forEach { (body, step) -> assertWithMessage(body).that(parcel(body).step).isEqualTo(step) }
    }

    @Test
    fun `an item is named only when the message names one`() {
        assertThat(parcel("Your order of Steel Bottle has been shipped").item).isEqualTo("Steel Bottle")
        assertThat(parcel("Your order of Rs 499 has been shipped").item).isNull()
        assertThat(parcel("Your order 12345 is out for delivery").item).isNull()
    }

    @Test
    fun `money reminders keep their kind, and a plan about to end is a recharge`() {
        fun kind(
            type: ReminderType,
            body: String?,
            amount: Double? = 100.0,
        ) = DueReader.read(type, null, amountDue = amount, sender = "VM-SAMPLE", body = body).kind

        assertThat(kind(ReminderType.CREDIT_CARD, null)).isEqualTo(DueKind.CARD_BILL)
        assertThat(kind(ReminderType.INSURANCE, null)).isEqualTo(DueKind.POLICY)
        assertThat(kind(ReminderType.OTHER, null)).isEqualTo(DueKind.BILL)
        assertThat(kind(ReminderType.OTHER, "Your electricity bill of Rs 100 is due on 12-01-27")).isEqualTo(DueKind.BILL)
        assertThat(kind(ReminderType.OTHER, "Your plan expires tomorrow. Recharge now.")).isEqualTo(DueKind.RECHARGE)
        assertThat(kind(ReminderType.SUBSCRIPTION, "Your membership renews on 12-01-27")).isEqualTo(DueKind.SUBSCRIPTION)
        assertThat(kind(ReminderType.OTHER, "Library books to return by 12-01-27", amount = null)).isEqualTo(DueKind.OTHER_DATE)
        assertThat(kind(ReminderType.OTHER, "Library books to return by 12-01-27")).isEqualTo(DueKind.BILL)
    }

    @Test
    fun `a card whose message is gone keeps what its label says`() {
        val info = travel("Bus \u00b7 Hosur to Salem \u00b7 dep 21:15", body = null)
        assertThat(info).isEqualTo(DueInfo(DueKind.BUS, DueDetails(from = "Hosur", to = "Salem", time = LocalTime.of(21, 15))))
        assertThat(travel(null, body = null)).isEqualTo(DueInfo(DueKind.TRIP))
        assertThat(travel("PNR xx1CD2", body = null).details.pnrTail).isEqualTo("1CD2")
        assertThat(travel("PNR xx1CD2", "Flight and train PNR AB1CD2").kind).isEqualTo(DueKind.TRIP)
    }

    @Test
    fun `clock times`() {
        assertThat(BookingText.clock("12:05 am")).isEqualTo(LocalTime.of(0, 5))
        assertThat(BookingText.clock("12 PM")).isEqualTo(LocalTime.NOON)
        assertThat(BookingText.clock("6.10")).isEqualTo(LocalTime.of(6, 10))
        assertThat(BookingText.clock("2130")).isEqualTo(LocalTime.of(21, 30))
        assertThat(BookingText.clock("25:10")).isNull()
        assertThat(BookingText.clock("N.A.")).isNull()
    }
}
