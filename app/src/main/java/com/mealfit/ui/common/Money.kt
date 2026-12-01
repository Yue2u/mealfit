package com.mealfit.ui.common

import java.text.NumberFormat
import java.util.Currency
import java.util.Locale

/**
 * Prices are stored in one reference currency until the location/currency
 * stage. Formatting uses that currency explicitly so amounts never silently
 * pick up the wrong symbol from the system locale.
 */
fun formatMoney(amount: Double, currencyCode: String = "USD"): String {
    val format = NumberFormat.getCurrencyInstance(Locale.US)
    runCatching { format.currency = Currency.getInstance(currencyCode) }
    return format.format(amount)
}
