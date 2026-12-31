package app.clearsms.ui.finance

import androidx.annotation.StringRes
import app.clearsms.R
import app.clearsms.data.db.TransactionEntity
import app.clearsms.domain.model.MerchantCategory

/** A category's name, for a bank row and a cash row alike. */
@StringRes
internal fun MerchantCategory.label(): Int =
    when (this) {
        MerchantCategory.FOOD -> R.string.category_food
        MerchantCategory.TRANSPORTATION -> R.string.category_transport
        MerchantCategory.TRAVEL_HOTEL -> R.string.finance_spend_travel
        MerchantCategory.SHOPPING -> R.string.category_shopping
        MerchantCategory.UTILITY_BILL -> R.string.category_utility_bills
        MerchantCategory.EDUCATION -> R.string.category_education
        MerchantCategory.HOSPITAL -> R.string.category_hospital
        MerchantCategory.ENTERTAINMENT -> R.string.category_entertainment
        MerchantCategory.INVESTMENT -> R.string.category_investment
        MerchantCategory.TRANSFER -> R.string.category_transfer
        MerchantCategory.RECHARGE -> R.string.category_recharge
        MerchantCategory.OTHER -> R.string.category_other
    }

/** What kind of payment [tx] was; null when the app does not know. */
@StringRes
internal fun transactionCategoryLabel(tx: TransactionEntity): Int? =
    when {
        RechargeTransactions.isRecharge(tx) -> R.string.category_recharge
        tx.category == MerchantCategory.OTHER -> null
        else -> tx.category.label()
    }
