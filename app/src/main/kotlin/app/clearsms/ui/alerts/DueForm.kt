package app.clearsms.ui.alerts

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Event
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.clearsms.R
import app.clearsms.data.repository.DueDraft
import app.clearsms.domain.cash.CashAmountInput
import app.clearsms.domain.model.CurrencyCatalog
import app.clearsms.ui.common.ClockFormat
import app.clearsms.ui.common.rememberDisplayLocale
import app.clearsms.ui.common.rememberIs24Hour
import app.clearsms.ui.components.AppAlertDialog
import app.clearsms.ui.components.AppDatePickerDialog
import app.clearsms.ui.components.AppSheet
import app.clearsms.ui.components.AppTextField
import app.clearsms.ui.components.AppTimePicker
import app.clearsms.ui.components.DialogButton
import app.clearsms.ui.components.QuietButton
import app.clearsms.ui.components.TooltipIconButton
import app.clearsms.ui.theme.AppSection
import app.clearsms.ui.theme.SectionTheme
import app.clearsms.work.ReminderAlarmScheduler
import java.math.BigDecimal
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

/**
 * "Add to Due" for one message, filled in with what Iris could read. The
 * date is the one thing it needs: Due holds what happens on a day.
 */
@Composable
fun DueFormSheet(
    messageId: Long,
    /** Who sent it, for a message that names nothing better. */
    senderName: String,
    onDismiss: () -> Unit,
    /** True when it is new in Due, false when an entry changed. */
    onSaved: (added: Boolean) -> Unit,
    viewModel: DueFormViewModel = hiltViewModel(key = "due_form_$messageId"),
) {
    LaunchedEffect(messageId) { viewModel.load(messageId) }
    val draft by viewModel.draft.collectAsStateWithLifecycle()
    val loaded = draft ?: return
    SectionTheme(AppSection.ALERTS) {
        DueForm(
            draft = loaded,
            senderName = senderName,
            onDismiss = onDismiss,
            onSave = { title, date, time, amount ->
                viewModel.save(messageId, title, date, time, amount)
                onSaved(!loaded.inDue)
            },
        )
    }
}

@Composable
private fun DueForm(
    draft: DueDraft,
    senderName: String,
    onDismiss: () -> Unit,
    onSave: (String, LocalDate, LocalTime?, Double?) -> Unit,
) {
    val locale = rememberDisplayLocale()
    val is24Hour = rememberIs24Hour()
    val firstTitle = draft.title ?: listOfNotNull(draft.kind?.displayName() ?: senderName, draft.about).joinToString(", ")
    var title by rememberSaveable { mutableStateOf(firstTitle) }
    var day by rememberSaveable { mutableStateOf(draft.date?.toEpochDay()) }
    var minutes by rememberSaveable { mutableStateOf(draft.time?.let { it.hour * 60 + it.minute }) }
    var amountText by rememberSaveable { mutableStateOf(draft.amount?.let(::plainAmount).orEmpty()) }
    var pickingDate by rememberSaveable { mutableStateOf(false) }
    var pickingTime by rememberSaveable { mutableStateOf(false) }

    val date = day?.let(LocalDate::ofEpochDay)
    val time = minutes?.let { LocalTime.of(it / 60, it % 60) }
    // Due amounts are always rupees (see ReminderParser).
    val amount = CashAmountInput.parse(amountText, CurrencyCatalog.INR_CODE)
    val amountWrong = amountText.isNotBlank() && amount == null
    val dayFormat = DateTimeFormatter.ofPattern("EEE, d MMMM", locale)

    AppSheet(
        onDismissRequest = onDismiss,
        title = stringResource(if (draft.inDue) R.string.due_form_change else R.string.action_add_to_due),
        confirmButton = {
            DialogButton(
                enabled = title.isNotBlank() && date != null && !amountWrong,
                onClick = { date?.let { onSave(title, it, time, amount) } },
            ) { Text(stringResource(R.string.due_form_save)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    ) {
        Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            AppTextField(
                value = title,
                onValueChange = { title = it.take(MAX_TITLE) },
                label = { Text(stringResource(R.string.due_form_title)) },
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                maxLines = 3,
                modifier = Modifier.fillMaxWidth(),
            )
            PickButton(
                icon = Icons.Outlined.Event,
                text = date?.format(dayFormat) ?: stringResource(R.string.due_form_pick_date),
                onClick = { pickingDate = true },
                modifier = Modifier.fillMaxWidth(),
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                PickButton(
                    icon = Icons.Outlined.Schedule,
                    text = time?.let { ClockFormat.clock(it, is24Hour, locale) } ?: stringResource(R.string.due_form_add_time),
                    onClick = { pickingTime = true },
                    modifier = Modifier.weight(1f),
                )
                if (time != null) {
                    TooltipIconButton(
                        label = stringResource(R.string.due_form_clear_time),
                        onClick = { minutes = null },
                        icon = Icons.Outlined.Close,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            AppTextField(
                value = amountText,
                onValueChange = { amountText = it },
                label = { Text(stringResource(R.string.due_form_amount)) },
                prefix = { Text(CurrencyCatalog.of(CurrencyCatalog.INR_CODE).symbol) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                isError = amountWrong,
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            Text(
                text = reminderText(date, time, dayFormat, is24Hour),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
    if (pickingDate) {
        DayPicker(
            chosen = date,
            onDismiss = { pickingDate = false },
            onPick = {
                day = it.toEpochDay()
                pickingDate = false
            },
        )
    }
    if (pickingTime) {
        ClockPicker(
            chosen = time,
            onDismiss = { pickingTime = false },
            onPick = {
                minutes = it.hour * 60 + it.minute
                pickingTime = false
            },
        )
    }
}

/** When the reminder comes, so nobody has to guess. */
@Composable
private fun reminderText(
    date: LocalDate?,
    time: LocalTime?,
    dayFormat: DateTimeFormatter,
    is24Hour: Boolean,
): String {
    if (date == null) return stringResource(R.string.due_form_needs_date)
    val zone = ZoneId.systemDefault()
    val now = System.currentTimeMillis()
    val due = date.atStartOfDay(zone).toInstant().toEpochMilli()
    val at =
        ReminderAlarmScheduler.triggerTimeFor(due, now, time, zone, createdAtMs = now)
            ?: return stringResource(R.string.due_form_no_reminder)
    val moment = Instant.ofEpochMilli(at).atZone(zone)
    return stringResource(
        R.string.due_form_reminder,
        moment.format(dayFormat),
        ClockFormat.clock(moment.toLocalTime(), is24Hour, rememberDisplayLocale()),
    )
}

@Composable
private fun PickButton(
    icon: ImageVector,
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    QuietButton(onClick = onClick, modifier = modifier.heightIn(min = 52.dp)) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(12.dp))
        Text(text, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DayPicker(
    chosen: LocalDate?,
    onDismiss: () -> Unit,
    onPick: (LocalDate) -> Unit,
) {
    val state =
        rememberDatePickerState(
            initialSelectedDateMillis =
                (chosen ?: LocalDate.now())
                    .atStartOfDay(ZoneOffset.UTC)
                    .toInstant()
                    .toEpochMilli(),
            selectableDates = TodayOrLater,
        )
    AppDatePickerDialog(
        state = state,
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(
                enabled = state.selectedDateMillis != null,
                onClick = { state.selectedDateMillis?.let { onPick(Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate()) } },
            ) { Text(stringResource(R.string.action_done)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ClockPicker(
    chosen: LocalTime?,
    onDismiss: () -> Unit,
    onPick: (LocalTime) -> Unit,
) {
    val start = chosen ?: LocalTime.of(9, 0)
    val state = rememberTimePickerState(initialHour = start.hour, initialMinute = start.minute, is24Hour = rememberIs24Hour())
    AppAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.due_form_add_time)) },
        text = { AppTimePicker(state) },
        confirmButton = {
            DialogButton(onClick = { onPick(LocalTime.of(state.hour, state.minute)) }) { Text(stringResource(R.string.action_done)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
private object TodayOrLater : SelectableDates {
    override fun isSelectableDate(utcTimeMillis: Long): Boolean =
        Instant.ofEpochMilli(utcTimeMillis).atZone(ZoneOffset.UTC).toLocalDate() >= LocalDate.now()

    override fun isSelectableYear(year: Int): Boolean = year >= LocalDate.now().year
}

/** "1240" or "1240.5", as someone would type it. */
private fun plainAmount(amount: Double): String = BigDecimal.valueOf(amount).stripTrailingZeros().toPlainString()

private const val MAX_TITLE = 80
