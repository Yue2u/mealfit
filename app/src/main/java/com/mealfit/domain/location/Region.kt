package com.mealfit.domain.location

import com.mealfit.domain.search.Allergen
import com.mealfit.domain.search.Diet
import com.mealfit.domain.search.UnitSystem

/**
 * One price region: a currency zone plus the conversion and price level used
 * to turn the bundled USD prices into local estimates.
 *
 * Currency follows the region, not the UI language: a Russian-language app in
 * Germany still shows euros.
 */
data class Region(
    val code: String,
    val currency: String,
    val currencyRate: Double,
    val priceFactor: Double,
    val defaultCity: String,
    val cities: List<String>,
    val countries: Set<String>,
    val defaultWeeklyBudget: Double = 70.0,
)

class RegionCatalog(val regions: List<Region>) {

    val default: Region = regions.firstOrNull { it.code == DEFAULT_CODE }
        ?: regions.first()

    fun byCode(code: String?): Region = regions.firstOrNull {
        it.code.equals(code, ignoreCase = true)
    } ?: default

    /**
     * Maps an ISO country code (from Geocoder or the device locale) to the
     * price region. Unknown countries fall back to the default region.
     */
    fun regionForCountry(countryCode: String?): Region {
        val country = countryCode?.uppercase() ?: return default
        return regions.firstOrNull { country in it.countries } ?: default
    }

    private companion object {
        const val DEFAULT_CODE = "US"
    }
}

data class UserSettings(
    val region: Region,
    val city: String,
    val weeklyBudget: Double,
    val eaters: Int = 1,
    val diet: Diet = Diet.Any,
    val allergies: Set<Allergen> = emptySet(),
    val units: UnitSystem = UnitSystem.Metric,
    val targetKcal: Int = 2000,
    val targetProtein: Double = 100.0,
    val targetFat: Double = 70.0,
    val targetCarbs: Double = 250.0,
)
