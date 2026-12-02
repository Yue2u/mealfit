package com.mealfit.domain.pricing

/**
 * Currency rates fetched from an open exchange-rate API. Only the conversion
 * changes: the grocery price level for a region stays bundled with the app, so
 * a bad or missing network never breaks budgeting.
 */
data class CurrencyRates(
    val base: String,
    val fetchedAtEpochMillis: Long,
    val source: String,
    val rates: Map<String, Double>,
) {
    fun rateFor(currency: String): Double? =
        rates[currency.uppercase()]?.takeIf { it > 0 }

    fun isFresh(nowEpochMillis: Long, maxAgeMillis: Long = DEFAULT_MAX_AGE_MS): Boolean =
        fetchedAtEpochMillis > 0 && nowEpochMillis - fetchedAtEpochMillis in 0..maxAgeMillis

    companion object {
        const val DEFAULT_MAX_AGE_MS = 7L * 24 * 60 * 60 * 1000
    }
}
