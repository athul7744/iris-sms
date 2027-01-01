package app.clearsms.ui.alerts

import android.text.format.DateFormat
import androidx.annotation.StringRes
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.AccountBalance
import androidx.compose.material.icons.outlined.Autorenew
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ConfirmationNumber
import androidx.compose.material.icons.outlined.CreditCard
import androidx.compose.material.icons.outlined.DirectionsBus
import androidx.compose.material.icons.outlined.Event
import androidx.compose.material.icons.outlined.EventAvailable
import androidx.compose.material.icons.outlined.Flight
import androidx.compose.material.icons.outlined.Hotel
import androidx.compose.material.icons.outlined.LocalShipping
import androidx.compose.material.icons.outlined.LocalTaxi
import androidx.compose.material.icons.outlined.Luggage
import androidx.compose.material.icons.outlined.MedicalServices
import androidx.compose.material.icons.outlined.Savings
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.Smartphone
import androidx.compose.material.icons.outlined.Train
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.clearsms.R
import app.clearsms.data.db.ReminderEntity
import app.clearsms.domain.model.CurrencyCatalog
import app.clearsms.domain.model.MoneyFormat
import app.clearsms.domain.model.ReminderType
import app.clearsms.domain.parser.DeliveryStep
import app.clearsms.domain.parser.DueDetails
import app.clearsms.domain.parser.DueInfo
import app.clearsms.domain.parser.DueKind
import app.clearsms.domain.parser.DueReader
import app.clearsms.ui.common.ClockFormat
import app.clearsms.ui.common.rememberDisplayLocale
import app.clearsms.ui.common.rememberIs24Hour
import app.clearsms.ui.components.IconTile
import app.clearsms.ui.components.PillButton
import app.clearsms.ui.components.TooltipIconButton
import app.clearsms.ui.components.pressScale
import app.clearsms.ui.theme.AmountStyle
import app.clearsms.ui.theme.BarLabel
import app.clearsms.ui.theme.bubbleShape
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import kotlin.math.abs

/**
 * One reminder: an icon for its kind, what it is, the amount, and a quiet
 * line with the rest. A ticket adds its route and its seat, a parcel how far
 * it has got; both come from [info], which only live cards have. A late bill
 * passes [onMarkPaid]; another live card [onDismiss]; one in the Older
 * section [onDelete], plus [onRestore] to bring a dismissed one back.
 */
@Composable
internal fun ReminderCard(
    reminder: ReminderEntity,
    today: LocalDate,
    onOpen: () -> Unit,
    modifier: Modifier = Modifier,
    info: DueInfo? = null,
    movedIcons: MutableSet<Long>? = null,
    onMarkPaid: (() -> Unit)? = null,
    onDismiss: (() -> Unit)? = null,
    onRestore: (() -> Unit)? = null,
    onDelete: (() -> Unit)? = null,
) {
    val colors = MaterialTheme.colorScheme
    val kind = info?.kind ?: remember(reminder) { DueReader.kindOf(reminder.type, reminder.label) }
    val details = info?.details
    val typeName = kind.displayName()
    val plain = remember(reminder, typeName, kind) { alertText(reminder, typeName, kind) }
    val title =
        when {
            reminder.addedByUser -> plain.title
            kind == DueKind.HOTEL -> details?.name ?: details?.place ?: plain.title
            else -> details?.name ?: plain.title
        }
    val icon = kind.icon(details)
    Surface(modifier = modifier.fillMaxWidth(), shape = bubbleShape(), color = colors.surfaceContainerLow) {
        Column(
            Modifier
                .clickable(onClickLabel = stringResource(R.string.finance_open_source_sms), onClick = onOpen)
                .padding(bottom = if (onDelete != null) 4.dp else 12.dp),
        ) {
            Row(Modifier.padding(start = 12.dp, end = if (onDismiss != null) 0.dp else 14.dp)) {
                IconTile(
                    icon = icon,
                    modifier = Modifier.padding(top = 12.dp).size(38.dp),
                    container = colors.primaryContainer,
                    content = colors.onPrimaryContainer,
                )
                Column(Modifier.weight(1f).padding(start = 12.dp, top = 12.dp)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                    )
                    reminder.totalDue?.let { Text(text = rupees(it), style = AmountStyle) }
                    val line =
                        if (details != null && reminder.type == ReminderType.TRAVEL) {
                            bookingLine(typeName.takeIf { title != plain.title }, details, kind, title)
                                // A rule of the user's own can label a trip in any words.
                                .ifEmpty { if (details.from == null) plain.detail.orEmpty() else "" }
                        } else {
                            reminderLine(reminder, plain, details, today, late = onMarkPaid != null, old = onDelete != null)
                        }
                    if (line.isNotEmpty()) {
                        Text(text = line, style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
                    }
                }
                if (onDismiss != null) {
                    TooltipIconButton(
                        label = stringResource(R.string.alerts_dismiss) + ", " + title,
                        onClick = onDismiss,
                        icon = Icons.Outlined.Close,
                        tint = colors.onSurfaceVariant,
                    )
                }
            }
            if (details != null && movedIcons != null) {
                val from = details.from
                val to = details.to
                if (from != null && to != null) RouteLine(reminder.id, from, to, kind, icon, movedIcons)
                details.step?.let { DeliveryLine(reminder.id, it, icon, movedIcons) }
                TicketStub(details)
            }
            if (onMarkPaid != null) LateButtons(title, onMarkPaid, onOpen)
            if (onDelete != null) {
                // Older section: a dismissed card can come back; either
                // kind can be deleted for good.
                Row(Modifier.padding(start = 62.dp).offset(x = (-12).dp)) {
                    if (reminder.dismissedAt != null && onRestore != null) {
                        TextButton(onClick = onRestore) { Text(stringResource(R.string.alerts_restore)) }
                    }
                    TextButton(onClick = onDelete, colors = ButtonDefaults.textButtonColors(contentColor = colors.error)) {
                        Text(stringResource(R.string.alerts_delete_forever))
                    }
                }
            }
        }
    }
}

/** When and where a booking is; its route and seat have their own places on the card. */
@Composable
private fun bookingLine(
    typeName: String?,
    details: DueDetails,
    kind: DueKind,
    title: String,
): String {
    val locale = rememberDisplayLocale()
    val is24Hour = rememberIs24Hour()
    val clock = details.time?.let { ClockFormat.clock(it, is24Hour, locale) }
    return listOfNotNull(
        typeName,
        clock?.let { if (kind.isJourney) stringResource(R.string.alerts_leaves_at, it) else it },
        details.person?.takeIf { it !in title },
        details.place?.takeIf { it !in title },
        details.operator,
        details.boarding?.let { stringResource(R.string.alerts_boarding_at, it) },
    ).joinToString(", ")
}

@Composable
private fun reminderLine(
    reminder: ReminderEntity,
    text: AlertText,
    details: DueDetails?,
    today: LocalDate,
    late: Boolean,
    old: Boolean,
): String {
    val locale = rememberDisplayLocale()
    val is24Hour = rememberIs24Hour()
    return listOfNotNull(
        if (old) oldDateText(reminder, today) else null,
        if (late) lateText(reminder, today) else null,
        // Only one the user added has a time here.
        details?.time?.let { ClockFormat.clock(it, is24Hour, locale) },
        // The step says it is a parcel already.
        details?.step?.displayName() ?: text.type,
        details?.item,
        text.detail,
        text.reference?.let { stringResource(R.string.alerts_tracking_ref, it) },
        reminder.minDue?.let { stringResource(R.string.alerts_minimum, rupees(it)) },
        text.last4?.let { stringResource(R.string.finance_masked_account, it) },
    ).joinToString(", ")
}

/** From and to, with the vehicle resting halfway along a thin line. */
@Composable
private fun RouteLine(
    id: Long,
    from: String,
    to: String,
    kind: DueKind,
    icon: ImageVector,
    movedIcons: MutableSet<Long>,
) {
    val colors = MaterialTheme.colorScheme
    val style = MaterialTheme.typography.titleMedium
    val spoken = stringResource(R.string.alerts_route, from, to)
    val place = rememberMove(id, 0.5f, movedIcons)
    val painter = rememberVectorPainter(icon)
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(start = 14.dp, end = 14.dp, top = 12.dp)
                .clearAndSetSemantics { contentDescription = spoken },
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(from, Modifier.widthIn(max = 104.dp), style = style, maxLines = 2, overflow = TextOverflow.Ellipsis)
        Canvas(Modifier.weight(1f).height(24.dp)) {
            val half = 10.dp.toPx()
            val gap = half + 3.dp.toPx()
            val dot = 2.5.dp.toPx()
            val x = half + (size.width - 2 * half) * place.value
            val line = colors.outline
            drawCircle(line, dot, Offset(dot, center.y))
            drawCircle(line, dot, Offset(size.width - dot, center.y))
            if (x - gap > dot) drawLine(line, Offset(dot, center.y), Offset(x - gap, center.y), 1.dp.toPx())
            if (x + gap < size.width - dot) {
                drawLine(line, Offset(x + gap, center.y), Offset(size.width - dot, center.y), 1.dp.toPx())
            }
            translate(x - half, center.y - half) {
                // The plane icon points up; on the line it flies towards the other end.
                rotate(if (kind == DueKind.FLIGHT) 90f else 0f, Offset(half, half)) {
                    with(painter) { draw(Size(2 * half, 2 * half), colorFilter = ColorFilter.tint(colors.primary)) }
                }
            }
        }
        Text(to, Modifier.widthIn(max = 104.dp), style = style, maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}

/** Ordered, shipped, out for delivery, delivered: filled as far as the SMS says. The words are in the line above. */
@Composable
private fun DeliveryLine(
    id: Long,
    step: DeliveryStep,
    icon: ImageVector,
    movedIcons: MutableSet<Long>,
) {
    val colors = MaterialTheme.colorScheme
    val last = DeliveryStep.entries.lastIndex
    val place = rememberMove(id, step.ordinal / last.toFloat(), movedIcons)
    val painter = rememberVectorPainter(icon)
    Canvas(
        Modifier
            .fillMaxWidth()
            .padding(start = 14.dp, end = 14.dp, top = 10.dp)
            .height(24.dp),
    ) {
        val half = 10.dp.toPx()
        val gap = half + 3.dp.toPx()
        val length = size.width - 2 * half
        val x = half + length * place.value
        val thick = 2.dp.toPx()
        if (x + gap < size.width - half) {
            drawLine(colors.outlineVariant, Offset(x + gap, center.y), Offset(size.width - half, center.y), thick)
        }
        if (x - gap > half) drawLine(colors.primary, Offset(half, center.y), Offset(x - gap, center.y), thick)
        for (index in 0..last) {
            val stop = half + length * index / last
            // The truck stands on this one.
            if (abs(stop - x) < gap) continue
            drawCircle(if (stop < x) colors.primary else colors.outlineVariant, 4.dp.toPx(), Offset(stop, center.y))
        }
        translate(x - half, center.y - half) {
            with(painter) { draw(Size(2 * half, 2 * half), colorFilter = ColorFilter.tint(colors.primary)) }
        }
    }
}

/**
 * Where a card's icon stands on its line, from 0 to [rest]. It moves there
 * once, the first time the card shows, then stays. With the phone's
 * animations off it is there at once.
 */
@Composable
private fun rememberMove(
    id: Long,
    rest: Float,
    movedIcons: MutableSet<Long>,
): Animatable<Float, AnimationVector1D> {
    val place = remember(id) { Animatable(if (id in movedIcons) rest else 0f) }
    LaunchedEffect(id, rest) {
        movedIcons += id
        // Slower than Motion's: the eye follows this one.
        place.animateTo(rest, tween(durationMillis = 800, easing = FastOutSlowInEasing))
    }
    return place
}

/** Coach, seat and PNR below a dashed line, with a notch at each edge like a torn ticket. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TicketStub(details: DueDetails) {
    val facts =
        listOfNotNull(
            details.coach?.let { stringResource(R.string.alerts_coach) to it },
            details.seat?.let { stringResource(R.string.alerts_seat) to it },
            details.pnrTail?.let { stringResource(R.string.extract_key_pnr) to "xx$it" },
        )
    if (facts.isEmpty()) return
    val page = MaterialTheme.colorScheme.background
    val dashes = MaterialTheme.colorScheme.outline
    Canvas(Modifier.fillMaxWidth().padding(top = 8.dp).height(16.dp)) {
        val notch = 7.dp.toPx()
        drawCircle(page, notch, Offset(0f, center.y))
        drawCircle(page, notch, Offset(size.width, center.y))
        drawLine(
            color = dashes,
            start = Offset(notch * 2, center.y),
            end = Offset(size.width - notch * 2, center.y),
            strokeWidth = 1.dp.toPx(),
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 4.dp.toPx())),
        )
    }
    FlowRow(
        modifier = Modifier.padding(start = 14.dp, end = 14.dp, top = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(28.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        facts.forEach { (name, value) ->
            Column {
                Text(name, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(value, style = AmountStyle)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LateButtons(
    title: String,
    onMarkPaid: () -> Unit,
    onOpen: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    FlowRow(
        modifier = Modifier.padding(start = 12.dp, end = 12.dp, top = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        // Several cards carry these buttons; a screen reader needs to hear whose they are.
        val paid = stringResource(R.string.alerts_mark_paid)
        val read = stringResource(R.string.alerts_read_sms)
        PillButton(
            label = paid,
            icon = Icons.Outlined.Check,
            onClick = onMarkPaid,
            modifier = Modifier.semantics { contentDescription = "$paid, $title" },
        )
        val source = remember { MutableInteractionSource() }
        Button(
            onClick = onOpen,
            modifier =
                Modifier
                    .pressScale(source)
                    .heightIn(min = 48.dp)
                    .semantics { contentDescription = "$read, $title" },
            shape = MaterialTheme.shapes.small,
            colors =
                ButtonDefaults.buttonColors(
                    containerColor = colors.surfaceVariant,
                    contentColor = colors.onSurface,
                ),
            interactionSource = source,
        ) {
            Text(read, style = BarLabel, maxLines = 1)
        }
    }
}

/**
 * Bill figures come from the rupee-anchored reminder grammar ("Total due
 * Rs ..."), so they render as rupees.
 */
private fun rupees(amount: Double): String = MoneyFormat.format(amount, CurrencyCatalog.INR_CODE)

@Composable
private fun lateText(
    reminder: ReminderEntity,
    today: LocalDate,
): String? {
    val day = reminder.dueDay() ?: return null
    val late = ChronoUnit.DAYS.between(day, today).toInt()
    return pluralStringResource(R.plurals.alerts_due_days_ago, late, late)
}

/** When an Older card was due: it has no day beside it. */
@Composable
private fun oldDateText(
    reminder: ReminderEntity,
    today: LocalDate,
): String? {
    val date = reminder.dueDay()?.dateText(today) ?: return null
    return when (reminder.type) {
        ReminderType.TRAVEL -> date
        ReminderType.DELIVERY -> stringResource(R.string.alerts_expected_on, date)
        else -> stringResource(R.string.alerts_due_on, date)
    }
}

/** The year is left out only where it cannot be mistaken: 3 January, seen on 30 December, needs none. */
internal fun LocalDate.isNear(today: LocalDate): Boolean = abs(ChronoUnit.DAYS.between(this, today)) < 180

/** The day and month in the app language's own order, with the year when it is not [isNear]. */
@Composable
internal fun LocalDate.dateText(today: LocalDate): String {
    val locale = rememberDisplayLocale()
    val skeleton = if (isNear(today)) "dMMMM" else "dMMMMy"
    return remember(this, skeleton, locale) {
        format(DateTimeFormatter.ofPattern(DateFormat.getBestDateTimePattern(locale, skeleton), locale))
    }
}

private fun DueKind.icon(details: DueDetails?): ImageVector =
    when (this) {
        DueKind.FLIGHT -> Icons.Outlined.Flight
        DueKind.TRAIN -> Icons.Outlined.Train
        DueKind.BUS -> Icons.Outlined.DirectionsBus
        DueKind.CAB -> Icons.Outlined.LocalTaxi
        DueKind.TRIP -> Icons.Outlined.Luggage
        DueKind.HOTEL -> Icons.Outlined.Hotel
        DueKind.EVENT -> Icons.Outlined.ConfirmationNumber
        DueKind.APPOINTMENT -> if (details?.person != null) Icons.Outlined.MedicalServices else Icons.Outlined.EventAvailable
        DueKind.DELIVERY -> Icons.Outlined.LocalShipping
        DueKind.CARD_BILL -> Icons.Outlined.CreditCard
        DueKind.BILL -> Icons.AutoMirrored.Outlined.ReceiptLong
        DueKind.RECHARGE -> Icons.Outlined.Smartphone
        DueKind.SUBSCRIPTION -> Icons.Outlined.Autorenew
        DueKind.POLICY -> Icons.Outlined.Shield
        DueKind.EMI -> Icons.Outlined.AccountBalance
        DueKind.DEPOSIT -> Icons.Outlined.Savings
        DueKind.OTHER_DATE -> Icons.Outlined.Event
    }

@StringRes
internal fun DueKind.labelRes(): Int =
    when (this) {
        DueKind.FLIGHT -> R.string.alerts_type_flight
        DueKind.TRAIN -> R.string.alerts_type_train
        DueKind.BUS -> R.string.alerts_type_bus
        DueKind.CAB -> R.string.alerts_type_cab
        DueKind.TRIP -> R.string.alerts_type_travel
        DueKind.HOTEL -> R.string.alerts_type_hotel
        DueKind.EVENT -> R.string.alerts_type_booking
        DueKind.APPOINTMENT -> R.string.subcategory_appointment
        DueKind.DELIVERY -> R.string.alerts_type_delivery
        DueKind.CARD_BILL -> R.string.alerts_type_credit_card
        DueKind.BILL -> R.string.alerts_type_other
        DueKind.RECHARGE -> R.string.alerts_type_recharge
        DueKind.SUBSCRIPTION -> R.string.alerts_type_subscription
        DueKind.POLICY -> R.string.alerts_type_insurance
        DueKind.EMI -> R.string.alerts_type_emi
        DueKind.DEPOSIT -> R.string.alerts_type_deposit
        DueKind.OTHER_DATE -> R.string.alerts_type_date
    }

@Composable
internal fun DueKind.displayName(): String = stringResource(labelRes())

@Composable
private fun DeliveryStep.displayName(): String =
    stringResource(
        when (this) {
            DeliveryStep.ORDERED -> R.string.alerts_step_ordered
            DeliveryStep.SHIPPED -> R.string.alerts_step_shipped
            DeliveryStep.OUT_FOR_DELIVERY -> R.string.alerts_step_out
            DeliveryStep.DELIVERED -> R.string.alerts_step_delivered
        },
    )
