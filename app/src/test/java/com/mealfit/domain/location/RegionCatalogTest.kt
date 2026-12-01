package com.mealfit.domain.location

import org.junit.Assert.assertEquals
import org.junit.Test

class RegionCatalogTest {

    private val us = Region(
        code = "US",
        currency = "USD",
        currencyRate = 1.0,
        priceFactor = 1.0,
        defaultCity = "New York",
        cities = listOf("New York"),
        countries = setOf("US"),
    )
    private val eu = Region(
        code = "EU",
        currency = "EUR",
        currencyRate = 0.92,
        priceFactor = 1.05,
        defaultCity = "Berlin",
        cities = listOf("Berlin", "Paris"),
        countries = setOf("DE", "FR"),
    )
    private val ru = Region(
        code = "RU",
        currency = "RUB",
        currencyRate = 90.0,
        priceFactor = 0.75,
        defaultCity = "Moscow",
        cities = listOf("Moscow"),
        countries = setOf("RU"),
    )

    private val catalog = RegionCatalog(listOf(us, eu, ru))

    @Test
    fun `maps country codes to price regions`() {
        assertEquals("EU", catalog.regionForCountry("DE").code)
        assertEquals("EU", catalog.regionForCountry("fr").code)
        assertEquals("RU", catalog.regionForCountry("RU").code)
        assertEquals("US", catalog.regionForCountry("US").code)
    }

    @Test
    fun `unknown or missing country falls back to the default region`() {
        assertEquals("US", catalog.regionForCountry(null).code)
        assertEquals("US", catalog.regionForCountry("ZZ").code)
    }

    @Test
    fun `finds a region by code ignoring case`() {
        assertEquals("EU", catalog.byCode("eu").code)
        assertEquals("US", catalog.byCode("unknown").code)
    }

    @Test
    fun `falls back to the first region when the default code is absent`() {
        val custom = RegionCatalog(listOf(eu, ru))

        assertEquals("EU", custom.default.code)
    }
}
