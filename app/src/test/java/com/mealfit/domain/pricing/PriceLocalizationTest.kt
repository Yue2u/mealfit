package com.mealfit.domain.pricing

import com.mealfit.domain.location.Region
import org.junit.Assert.assertEquals
import org.junit.Test

class PriceLocalizationTest {

    private val eu = Region(
        code = "EU",
        currency = "EUR",
        currencyRate = 0.92,
        priceFactor = 1.05,
        defaultCity = "Berlin",
        cities = listOf("Berlin"),
        countries = setOf("DE"),
    )

    @Test
    fun `localizes prices with the region currency and multipliers`() {
        val base = PriceTable(
            entries = listOf(PriceEntry("chicken", pricePerKg = 10.0)),
            currency = "USD",
        )

        val localized = base.localized(eu)

        assertEquals(9.66, localized.pricePerKg("chicken")!!, 0.001)
        assertEquals("EUR", localized.currency)
        assertEquals(0.00966, localized.meaningfulAmount, 0.000001)
    }

    @Test
    fun `keeps the base table untouched`() {
        val base = PriceTable(
            entries = listOf(PriceEntry("chicken", pricePerKg = 10.0)),
            currency = "USD",
        )

        base.localized(eu)

        assertEquals(10.0, base.pricePerKg("chicken")!!, 0.001)
        assertEquals("USD", base.currency)
    }
}
