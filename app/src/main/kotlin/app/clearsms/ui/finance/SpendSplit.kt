package app.clearsms.ui.finance

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.clearsms.R
import app.clearsms.data.db.TransactionEntity
import app.clearsms.domain.model.MerchantCategory
import app.clearsms.domain.model.MoneyFormat
import app.clearsms.domain.model.TransactionType

/** The kinds of spending on the Money page. */
enum class SpendGroup(
    @param:StringRes val label: Int,
) {
    BILLS(R.string.finance_spend_bills),
    FOOD(R.string.finance_spend_food),
    SHOPPING(R.string.finance_spend_shopping),
    TRAVEL(R.string.finance_spend_travel),
    OTHER(R.string.finance_spend_other),
    ;

    companion object {
        fun of(category: MerchantCategory): SpendGroup =
            when (category) {
                MerchantCategory.UTILITY_BILL, MerchantCategory.RECHARGE -> BILLS

                MerchantCategory.FOOD -> FOOD

                MerchantCategory.SHOPPING -> SHOPPING

                MerchantCategory.TRANSPORTATION, MerchantCategory.TRAVEL_HOTEL -> TRAVEL

                MerchantCategory.ENTERTAINMENT,
                MerchantCategory.EDUCATION,
                MerchantCategory.HOSPITAL,
                MerchantCategory.INVESTMENT,
                MerchantCategory.TRANSFER,
                MerchantCategory.OTHER,
                -> OTHER
            }
    }
}

data class SpendShare(
    val group: SpendGroup,
    val amount: Double,
)

object SpendSplit {
    /** Debits in [counted] by group: largest first, Other last, empty groups left out. */
    fun of(counted: List<TransactionEntity>): List<SpendShare> =
        counted
            .filter { it.type == TransactionType.DEBIT }
            .groupBy { SpendGroup.of(it.category) }
            .map { (group, rows) -> SpendShare(group, rows.sumOf { it.amount }) }
            .filter { it.amount > 0 }
            .sortedWith(compareBy<SpendShare> { it.group == SpendGroup.OTHER }.thenByDescending { it.amount })
}

/** The month's spending by kind, one bar each. The largest fills its track. */
@Composable
internal fun SpendBars(
    shares: List<SpendShare>,
    currency: String,
    modifier: Modifier = Modifier,
) {
    val largest = shares.maxOfOrNull { it.amount }?.takeIf { it > 0 } ?: return
    val stacked = FinanceRowLayout.amountBelowName()
    Column(modifier, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        shares.forEach { share ->
            val part = (share.amount / largest).toFloat()
            Column(Modifier.semantics(mergeDescendants = true) {}) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = stringResource(share.group.label),
                        style = MaterialTheme.typography.bodyMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = if (stacked) Modifier.weight(1f) else Modifier.width(86.dp),
                    )
                    if (!stacked) SpendTrack(part, Modifier.weight(1f))
                    Text(
                        text = MoneyFormat.format(share.amount, currency),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        textAlign = TextAlign.End,
                        maxLines = 1,
                        modifier = if (stacked) Modifier else Modifier.widthIn(min = 74.dp),
                    )
                }
                if (stacked) SpendTrack(part, Modifier.fillMaxWidth().padding(top = 6.dp))
            }
        }
    }
}

/** The amount beside it says the same in words. */
@Composable
private fun SpendTrack(
    part: Float,
    modifier: Modifier,
) {
    Box(modifier.height(10.dp).background(MaterialTheme.colorScheme.surfaceVariant, CircleShape)) {
        Box(Modifier.fillMaxWidth(part).fillMaxHeight().background(MaterialTheme.colorScheme.primary, CircleShape))
    }
}
