package app.clearsms.ui.finance

import androidx.annotation.StringRes
import app.clearsms.R
import app.clearsms.data.db.AccountEntity
import app.clearsms.data.db.TransactionEntity
import app.clearsms.domain.model.AccountType

/** The main figure of an account's statement. */
data class AccountFigure(
    @param:StringRes val label: Int,
    val amount: Double,
    val currency: String,
    /** When the figure was true; null when no message tells. */
    val asOf: Long?,
) {
    companion object {
        /** Null when no message has given a figure yet. */
        fun of(
            account: AccountEntity,
            transactions: List<TransactionEntity>,
        ): AccountFigure? {
            val (label, amount) =
                if (account.type == AccountType.CREDIT_CARD) {
                    val figures = CreditCardFigures.compute(account.availableLimit, account.lastKnownBalance, account.creditLimit)
                    when (val headline = CreditCardFigures.headline(figures)) {
                        is CardHeadline.AvailableLimit -> R.string.finance_available_limit to headline.amount
                        is CardHeadline.Outstanding -> R.string.finance_outstanding to headline.amount
                        CardHeadline.NoData -> return null
                    }
                } else {
                    R.string.account_balance to (account.lastKnownBalance ?: return null)
                }
            return AccountFigure(label, amount, account.currency, asOf(account, amount, transactions))
        }

        /**
         * A transaction moves [AccountEntity.lastUpdated] even when its SMS
         * gives no balance, so that time alone would date an old figure as new.
         */
        private fun asOf(
            account: AccountEntity,
            amount: Double,
            transactions: List<TransactionEntity>,
        ): Long? {
            val newest = transactions.maxOfOrNull { it.timestamp } ?: return account.lastUpdated
            if (account.lastUpdated > newest) return account.lastUpdated
            return transactions.filter { it.balance == amount }.maxOfOrNull { it.timestamp }
        }
    }
}
