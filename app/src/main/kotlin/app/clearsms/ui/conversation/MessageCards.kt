package app.clearsms.ui.conversation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import app.clearsms.R
import app.clearsms.data.db.DeliveryStatus
import app.clearsms.domain.model.CurrencyCatalog
import app.clearsms.domain.model.MoneyFormat
import app.clearsms.ui.common.rememberDisplayLocale
import app.clearsms.ui.components.AmountKind
import app.clearsms.ui.components.AmountText
import app.clearsms.ui.components.OtpCodeFit
import app.clearsms.ui.components.PillButton
import app.clearsms.ui.components.amountKindOf
import app.clearsms.ui.components.extractKeyLabel
import app.clearsms.ui.components.extractValueLabel
import app.clearsms.ui.components.isBillDetails
import app.clearsms.ui.components.isBooking
import app.clearsms.ui.components.parsedAmount
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * The money part of a bank or bill message, attached to its bubble. Null
 * when the message has no amount with a known meaning.
 */
internal data class MoneyCard(
    val amount: Double,
    val currency: String,
    val kind: AmountKind,
    /** The key and value that name the amount: the merchant, else the type, else the total due. */
    val title: Pair<String, String>?,
    /** Extract keys shown as small facts, in order. */
    val facts: List<Pair<String, String>>,
) {
    /** What the card already shows, so the tapped detail card does not repeat it. */
    val shownKeys: Set<String>
        get() = facts.mapTo(mutableSetOf("amount", "total_due", "currency", "type")) { it.first } + listOfNotNull(title?.first)

    companion object {
        private val FACTS = listOf("account_last4", "balance", "due_date", "min_due")

        fun from(details: Map<String, String>): MoneyCard? {
            val bill = isBillDetails(details)
            val kind = amountKindOf(details) ?: return null
            // A balance-only message has no movement to show here.
            if (!bill && kind == AmountKind.BALANCE) return null
            val total = if (bill) details["total_due"] else null
            val currency = details["currency"] ?: CurrencyCatalog.INR_CODE
            val amount = (total ?: details["amount"])?.let { parsedAmount(it, currency) } ?: return null
            return MoneyCard(
                amount = amount,
                currency = currency,
                kind = kind,
                title =
                    (if (bill) listOf("merchant", "bank") else listOf("merchant", "type")).firstNotNullOfOrNull { key ->
                        details[key]?.let {
                            key to
                                it
                        }
                    },
                facts = FACTS.mapNotNull { key -> details[key]?.let { key to it } },
            )
        }
    }
}

/** What the app read from a message, as the tag beside its time. */
sealed interface MessageFact {
    /** An amount that moved, and who it went to or came from. */
    data class Money(
        val text: String,
    ) : MessageFact

    data class Due(
        val date: String,
        /** The day something happens rather than falls due. */
        val booked: Boolean = false,
    ) : MessageFact

    companion object {
        fun from(
            details: Map<String, String>,
            locale: Locale,
        ): MessageFact? {
            val due = details["due_date"]?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
            if (due != null) return Due(due.format(DateTimeFormatter.ofPattern("d MMM", locale)), isBooking(details))
            val card = MoneyCard.from(details) ?: return null
            val amount =
                if (card.kind == AmountKind.CREDIT) {
                    MoneyFormat.signed(card.amount, positive = true, currencyCode = card.currency)
                } else {
                    MoneyFormat.format(card.amount, card.currency)
                }
            return Money(listOfNotNull(amount, details["merchant"]).joinToString(", "))
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun MoneyCardContent(
    card: MoneyCard,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            itemVerticalAlignment = Alignment.CenterVertically,
        ) {
            AmountText(
                amount = card.amount,
                currency = card.currency,
                kind = card.kind,
                style = MaterialTheme.typography.headlineSmall,
                modifier = Modifier.padding(end = 12.dp),
            )
            card.title?.let { (key, value) ->
                Text(
                    text = extractValueLabel(key, value),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
        if (card.facts.isNotEmpty()) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(22.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                card.facts.forEach { (key, value) -> Fact(key, value, card.currency) }
            }
        }
    }
}

@Composable
private fun Fact(
    key: String,
    value: String,
    currency: String,
) {
    val locale = rememberDisplayLocale()
    Column {
        Text(
            text = if (key == "account_last4") stringResource(R.string.conversation_card_account) else extractKeyLabel(key),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        // Balances come from rupee phrases; a bill's minimum is in the bill's currency.
        val valueCurrency = if (key == "balance") CurrencyCatalog.INR_CODE else currency
        val number = if (key == "balance" || key == "min_due") parsedAmount(value, valueCurrency) else null
        if (number != null) {
            AmountText(
                amount = number,
                currency = valueCurrency,
                kind = AmountKind.BALANCE,
                style = MaterialTheme.typography.bodyMedium,
            )
        } else {
            val shown =
                when (key) {
                    "account_last4" -> {
                        stringResource(R.string.finance_masked_account, value)
                    }

                    "due_date" -> {
                        runCatching {
                            LocalDate
                                .parse(
                                    value,
                                ).format(DateTimeFormatter.ofPattern("d MMM", locale))
                        }.getOrDefault(value)
                    }

                    else -> {
                        value
                    }
                }
            Text(shown, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
        }
    }
}

/** The code in large type with its Copy button. Wraps to two lines when the text is large. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun OtpCardContent(
    code: String,
    onCopy: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val announced = OtpCodeFit.spaced(code)
    FlowRow(
        modifier = modifier.fillMaxWidth().padding(start = 16.dp, end = 10.dp, top = 8.dp, bottom = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = OtpCodeFit.grouped(code),
            style = MaterialTheme.typography.headlineMedium,
            letterSpacing = 0.04.em,
            maxLines = 1,
            softWrap = false,
            // Read digit by digit, however it is drawn.
            modifier = Modifier.padding(end = 12.dp).semantics { contentDescription = announced },
        )
        PillButton(
            label = stringResource(R.string.action_copy_otp),
            icon = Icons.Outlined.ContentCopy,
            onClick = onCopy,
            elevation = 0.dp,
        )
    }
}

/** Which bubbles belong together. */
internal object BubbleGrouping {
    private const val MINUTE_MS = 60_000L

    /**
     * True when [newer] follows [item] from the same side in the same minute
     * with the same SIM and status, so one time line under the last bubble
     * speaks for both. Sending, failed and scheduled messages keep their own.
     */
    fun continues(
        item: ConversationItem,
        newer: ConversationItem?,
    ): Boolean =
        newer != null &&
            item.outgoing == newer.outgoing &&
            item.timestamp / MINUTE_MS == newer.timestamp / MINUTE_MS &&
            item.message?.subscriptionId == newer.message?.subscriptionId &&
            item.deliveryStatus == newer.deliveryStatus &&
            item.deliveryStatus !in OWN_LINE

    private val OWN_LINE =
        setOf(
            DeliveryStatus.SENDING,
            DeliveryStatus.FAILED,
            DeliveryStatus.SCHEDULED,
        )
}
