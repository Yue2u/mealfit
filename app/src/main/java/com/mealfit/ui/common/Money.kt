package com.mealfit.ui.common

import java.text.NumberFormat
import java.util.Currency
import java.util.Locale

/**
 * Money is tied to the price region, not the UI language: a Russian-language
 * app in Germany still shows euros, formatted with Russian number grouping.
 */
fun formatMoney(
    amount: Double,
    currencyCode: String = "USD",
    locale: Locale = Locale.getDefault(),
): String {
    val format = NumberFormat.getCurrencyInstance(locale)
    runCatching { format.currency = Currency.getInstance(currencyCode) }
    return format.format(amount)
}
