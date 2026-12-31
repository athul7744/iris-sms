package app.clearsms.ui.finance

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.clearsms.R
import app.clearsms.data.db.TransactionEntity
import app.clearsms.ui.common.ClockFormat
import app.clearsms.ui.common.RelativeTime
import app.clearsms.ui.common.rememberRelativeTimeStrings
import app.clearsms.ui.components.AmountText
import app.clearsms.ui.components.SenderAvatar
import app.clearsms.ui.components.Unfold
import app.clearsms.ui.theme.AmountStyle
import java.time.Instant
import java.time.ZoneId

/**
 * One payment, in every list of the Money tab and on an account's statement.
 * A tap opens the SMS under it; its Open message button leads to the
 * conversation. It says only what the SMS and the user said: with no payee
 * in the SMS the bank's name stands in and the line below says so.
 *
 * [withAccount] names the account and the day, for lists that mix them. A
 * statement has both in its headings, so its rows give the time and category.
 */
@Composable
internal fun TransactionRow(
    tx: TransactionEntity,
    withAccount: Boolean,
    richAvatars: Boolean,
    expanded: Boolean,
    onToggleExpanded: () -> Unit,
    loadSms: suspend () -> String?,
    balanceGated: Boolean,
    balancesRevealed: Boolean,
    onOpenMessage: () -> Unit,
    onAddNote: (() -> Unit)? = null,
) {
    val stacked = FinanceRowLayout.amountBelowName()
    val amount: @Composable () -> Unit = {
        AmountText(amount = tx.amount, currency = tx.currency, type = tx.type, style = AmountStyle)
    }
    val strings = rememberRelativeTimeStrings()
    val payee = tx.merchantName?.takeIf { it.isNotBlank() }
    val time =
        remember(tx.timestamp, strings, withAccount) {
            if (withAccount) {
                RelativeTime.format(tx.timestamp, strings)
            } else {
                ClockFormat.clock(Instant.ofEpochMilli(tx.timestamp).atZone(ZoneId.systemDefault()), strings.is24Hour, strings.locale)
            }
        }
    val about =
        if (withAccount) {
            listOfNotNull(tx.bankName.takeIf { payee != null && it.isNotBlank() }, accountTail(tx.accountNumber))
                .joinToString(" ")
                .ifBlank { null }
        } else {
            remember(tx) { transactionCategoryLabel(tx) }?.let { stringResource(it) }
        }
    val noPayee = if (payee == null) stringResource(R.string.finance_no_payee) else null
    Column {
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .clip(MaterialTheme.shapes.medium)
                    .clickable(
                        onClickLabel =
                            if (expanded) {
                                stringResource(R.string.finance_collapse_section)
                            } else {
                                stringResource(R.string.finance_expand_section)
                            },
                        onClick = onToggleExpanded,
                    ).heightIn(min = 64.dp)
                    .padding(vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // No badge: the picture is the payee's, and a payee is no bank.
            SenderAvatar(
                name = financeTransactionAvatarName(tx.merchantName, tx.bankName),
                richAvatars = richAvatars,
                isKnownSender = tx.bankName.isNotBlank(),
            )
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = payee ?: tx.bankName.ifBlank { stringResource(R.string.finance_transaction) },
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = listOfNotNull(time, about, noPayee).joinToString(", "),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                tx.note?.takeIf { it.isNotBlank() }?.let { note ->
                    Text(
                        text = stringResource(R.string.finance_your_note, note),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (stacked) amount()
            }
            if (!stacked) {
                Spacer(Modifier.width(12.dp))
                amount()
            }
        }
        Unfold(expanded) {
            TransactionExpansionDetails(
                tx = tx,
                loadSms = loadSms,
                balanceGated = balanceGated,
                balancesRevealed = balancesRevealed,
                onOpenMessage = onOpenMessage,
                onAddNote = onAddNote,
            )
        }
    }
}
