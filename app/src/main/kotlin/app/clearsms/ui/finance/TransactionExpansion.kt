package app.clearsms.ui.finance

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.dp
import app.clearsms.R
import app.clearsms.data.db.TransactionEntity
import app.clearsms.domain.model.CurrencyCatalog
import app.clearsms.domain.model.MoneyFormat
import app.clearsms.ui.components.BalanceMask
import app.clearsms.ui.components.pressScale
import app.clearsms.ui.theme.BarLabel
import app.clearsms.ui.theme.bubbleShape

/**
 * Pure state/content helpers behind [TransactionExpansionDetails], kept
 * separate for JVM tests. Every finance transaction list (the per-account
 * screen and the Money tab's Transactions/Recharges pills) routes its
 * inline expansion through this one component so the lists cannot drift.
 */
object TransactionExpansion {
    /**
     * One-expanded-row-at-a-time toggle: tapping the expanded row collapses
     * it, tapping any other row moves the single expansion there.
     */
    fun toggle(
        expandedId: Long?,
        tappedId: Long,
    ): Long? = if (expandedId == tappedId) null else tappedId

    /**
     * What the expansion renders. The full SMS [body] is ALWAYS part of the
     * content - independent of how many fields the parser extracted and of
     * the balance privacy gate. The body used to hide behind the balance
     * mask, which left sparse parses expanding to little more than a "Ref:"
     * line and forced a trip through "Open message" just to read the SMS.
     * Reading the message in place is the point of the expansion, so only
     * the PARSED balance figure stays maskable ([balanceMasked]); the raw
     * body is shown verbatim - a deliberate product decision.
     */
    data class Content(
        val balance: Double?,
        val balanceMasked: Boolean,
        val referenceNumber: String?,
        val body: String?,
    )

    fun content(
        tx: TransactionEntity,
        smsBody: String?,
        balanceMasked: Boolean,
    ): Content =
        Content(
            balance = tx.balance,
            balanceMasked = balanceMasked,
            referenceNumber = tx.referenceNumber,
            body = smsBody,
        )
}

/**
 * The bubble under an open transaction row: the FULL source SMS text, then
 * parsed detail (balance-after, reference), then the row's actions. Bodies
 * can be long - the text wraps freely and the hosting lazy list scrolls, so
 * nothing is truncated.
 *
 * [loadSms] resolves lazily so collapsed rows never touch the database;
 * [onAddNote] is optional because only the per-account list edits notes.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TransactionExpansionDetails(
    tx: TransactionEntity,
    loadSms: suspend () -> String?,
    balanceGated: Boolean,
    balancesRevealed: Boolean,
    onOpenMessage: () -> Unit,
    onAddNote: (() -> Unit)? = null,
) {
    var smsBody by remember(tx.id) { mutableStateOf<String?>(null) }
    LaunchedEffect(tx.id) {
        if (smsBody == null) smsBody = loadSms()
    }
    val content =
        TransactionExpansion.content(
            tx = tx,
            smsBody = smsBody,
            balanceMasked = BalanceMask.isMasked(balanceGated, balancesRevealed),
        )
    Surface(
        modifier = Modifier.fillMaxWidth().padding(top = 2.dp, bottom = 10.dp),
        shape = bubbleShape(),
        color = MaterialTheme.colorScheme.surfaceVariant,
        contentColor = MaterialTheme.colorScheme.onSurface,
    ) {
        Column(Modifier.padding(14.dp)) {
            content.body?.let { body ->
                Text(text = body, style = MaterialTheme.typography.bodyMedium)
                Spacer(Modifier.height(8.dp))
            }
            content.balance?.let { balance ->
                // "Balance after" is a real account balance, so the privacy gate
                // masks it like the Money tab; the transaction amount in the row
                // stays visible. It comes from a rupee-anchored phrase ("Avl
                // Bal: Rs ..."), so it is a rupee figure whatever the
                // transaction's own currency is.
                val balanceText =
                    if (content.balanceMasked) {
                        BalanceMask.mask(CurrencyCatalog.INR_CODE)
                    } else {
                        MoneyFormat.format(balance, CurrencyCatalog.INR_CODE)
                    }
                val hiddenDescription = stringResource(R.string.balance_hidden)
                Text(
                    text = stringResource(R.string.account_balance_after, balanceText),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier =
                        if (content.balanceMasked) {
                            Modifier.clearAndSetSemantics { contentDescription = hiddenDescription }
                        } else {
                            Modifier
                        },
                )
            }
            content.referenceNumber?.let {
                Text(
                    text = stringResource(R.string.account_reference, it),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            // Wraps in large text, where the two do not fit side by side.
            FlowRow(
                modifier = Modifier.padding(top = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                ExpansionButton(stringResource(R.string.account_open_message), onOpenMessage)
                onAddNote?.let { addNote -> ExpansionButton(stringResource(R.string.account_add_note), addNote) }
            }
        }
    }
}

@Composable
private fun ExpansionButton(
    label: String,
    onClick: () -> Unit,
) {
    val source = remember { MutableInteractionSource() }
    Button(
        onClick = onClick,
        interactionSource = source,
        shape = MaterialTheme.shapes.small,
        colors =
            ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                contentColor = MaterialTheme.colorScheme.onSurface,
            ),
        contentPadding = PaddingValues(horizontal = 18.dp),
        modifier = Modifier.pressScale(source).heightIn(min = 48.dp),
    ) {
        Text(label, style = BarLabel)
    }
}
