package com.mealfit.domain.pricing

import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.assertEquals
import org.junit.Test

class CurrencyRatesTest {

    private val rates = CurrencyRates(
        base = "USD",
        fetchedAtEpochMillis = 1_000_000,
        source = "test",
        rates = mapOf("RUB" to 82.5, "EUR" to 0.92, "ZERO" to 0.0),
    )

    @Test
    fun `looks up a currency case-insensitively`() {
        assertEquals(82.5, rates.rateFor("rub")!!, 0.0001)
        assertEquals(0.92, rates.rateFor("EUR")!!, 0.0001)
    }

    @Test
    fun `rejects missing and non-positive rates`() {
        assertNull(rates.rateFor("GBP"))
        assertNull(rates.rateFor("ZERO"))
    }

    @Test
    fun `reports freshness against the cache age`() {
        assertTrue(rates.isFresh(nowEpochMillis = 1_000_000 + 60_000))
        assertFalse(rates.isFresh(nowEpochMillis = 1_000_000 + 8L * 24 * 60 * 60 * 1000))
        assertFalse(rates.copy(fetchedAtEpochMillis = 0).isFresh(nowEpochMillis = 1_000_000))
    }
}
