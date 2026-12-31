package app.clearsms.ui.finance

import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.sp
import app.clearsms.R

/** A page's main figure shrinks to stay on one line. */
@Composable
internal fun mainFigureSize(): TextAutoSize =
    TextAutoSize.StepBased(minFontSize = 20.sp, maxFontSize = MaterialTheme.typography.displaySmall.fontSize)

/** "1234"; null for an issuer-keyed card account (see [maskedAccountLabel]). */
fun accountTail(accountNumber: String): String? = accountNumber.takeIf { number -> number.any { it.isDigit() } }

/** "Northbank 1234", or the bank alone. */
@Composable
internal fun accountName(
    bankName: String,
    accountNumber: String,
): String = listOfNotNull(bankName.ifBlank { stringResource(R.string.finance_unknown_bank) }, accountTail(accountNumber)).joinToString(" ")

/**
 * "xx1234" for a real masked tail; null for an issuer-keyed card account.
 *
 * A curated card product (Scapia Federal) never quotes account digits in
 * its SMS, so its account row carries a stable synthetic key instead of a
 * last-4 (see the ingestion-side account-identity rules). That key is an
 * internal identifier: rendering it as "xxSCAPIAFEDERAL" would present
 * noise as a card number, so such accounts show no masked-number line -
 * the issuer name already identifies the card.
 */
@Composable
fun maskedAccountLabel(accountNumber: String): String? =
    accountTail(accountNumber)?.let { stringResource(R.string.finance_masked_account, it) }
