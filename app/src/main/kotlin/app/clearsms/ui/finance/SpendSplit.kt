package app.clearsms.ui.finance

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.clearsms.R
import app.clearsms.data.db.TransactionEntity
import app.clearsms.domain.model.MerchantCategory
import app.clearsms.domain.model.MoneyFormat
import app.clearsms.domain.model.TransactionType

/** The parts of the month's spending bar. Colours are fixed, so a part keeps its colour every month. */
enum class SpendGroup(
    @param:StringRes val label: Int,
    internal val light: Color,
    internal val dark: Color,
) {
    BILLS(R.string.finance_spend_bills, Color(0xFF2F5BE0), Color(0xFF7EA2FF)),
    FOOD(R.string.finance_spend_food, Color(0xFFE07A00), Color(0xFFFF9D3C)),
    SHOPPING(R.string.finance_spend_shopping, Color(0xFFC02679), Color(0xFFF97FBF)),
    TRAVEL(R.string.finance_spend_travel, Color(0xFF0A8F83), Color(0xFF2DD4BF)),
    OTHER(R.string.finance_spend_other, Color(0xFF8A8A96), Color(0xFF7C7C88)),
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

/** Smallest share a part is drawn at, so a small one can still be seen. */
private const val MIN_DRAWN_SHARE = 0.02f

/** The month's spending as one bar, with each part's name and amount below. */
@Composable
internal fun SpendSplitChart(
    shares: List<SpendShare>,
    currency: String,
    modifier: Modifier = Modifier,
) {
    val total = shares.sumOf { it.amount }
    if (total <= 0) return
    val dark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val columns = if (LocalDensity.current.fontScale > 1.3f) 1 else 2
    Column(modifier) {
        // The list below says the same thing in words.
        Row(
            Modifier.fillMaxWidth().height(14.dp).clip(CircleShape),
            horizontalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            shares.forEach { share ->
                val part = (share.amount / total).toFloat().coerceAtLeast(MIN_DRAWN_SHARE)
                Box(Modifier.weight(part).fillMaxHeight().background(share.group.color(dark)))
            }
        }
        Spacer(Modifier.height(12.dp))
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            shares.chunked(columns).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                    row.forEach { SpendShareLabel(it, currency, dark, Modifier.weight(1f)) }
                    repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
}

private fun SpendGroup.color(isDark: Boolean): Color = if (isDark) dark else light

@Composable
private fun SpendShareLabel(
    share: SpendShare,
    currency: String,
    dark: Boolean,
    modifier: Modifier,
) {
    Row(
        modifier = modifier.semantics(mergeDescendants = true) {},
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(Modifier.size(10.dp).background(share.group.color(dark), CircleShape))
        Text(
            text = stringResource(share.group.label),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = MoneyFormat.format(share.amount, currency),
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
        )
    }
}
