package com.mealfit.domain.pricing

import com.mealfit.domain.location.Region
import com.mealfit.domain.matching.IngredientMatcher

data class PriceEntry(
    val name: String,
    val aliases: List<String> = emptyList(),
    val pricePerKg: Double,
)

/**
 * Bundled retail prices per kilogram. Prices are estimates for ranking and
 * budgeting, not shop quotes. Region-specific tables plug in here later.
 */
class PriceTable(
    val entries: List<PriceEntry>,
    val currency: String = "USD",
    /** Below this amount a price is rounding noise (a pinch of salt), not a dish cost. */
    val meaningfulAmount: Double = 0.01,
) {
    // Same memoization as NutritionTable: plans ask for the same ingredients
    // over and over, and each miss scans the whole price list.
    private val priceCache = java.util.concurrent.ConcurrentHashMap<String, Any>()

    fun pricePerKg(ingredient: String): Double? {
        priceCache[ingredient]?.let { cached ->
            return cached as? Double
        }
        val value = entries
            .firstOrNull { entry ->
                IngredientMatcher.matches(entry.name, ingredient) ||
                    entry.aliases.any { IngredientMatcher.matches(it, ingredient) }
            }
            ?.pricePerKg
        priceCache[ingredient] = value ?: MISSING_PRICE
        return value
    }

    /**
     * Converts the USD base table into a region: exchange rate times the local
     * grocery price level. [rateOverride] is a fresher currency rate fetched
     * online; the bundled rate stays the offline fallback. Values stay
     * estimates, not quotes.
     */
    fun localized(region: Region, rateOverride: Double? = null): PriceTable {
        val rate = rateOverride?.takeIf { it > 0 } ?: region.currencyRate
        return PriceTable(
            entries = entries.map { entry ->
                entry.copy(pricePerKg = entry.pricePerKg * rate * region.priceFactor)
            },
            currency = region.currency,
            meaningfulAmount = BASE_MEANINGFUL_AMOUNT * rate * region.priceFactor,
        )
    }

    private companion object {
        val MISSING_PRICE = Any()
        const val BASE_MEANINGFUL_AMOUNT = 0.01
    }
}

data class RecipeCost(
    val total: Double,
    val perServing: Double,
    val servings: Int,
    val matchedIngredients: Int,
    val totalIngredients: Int,
    val currency: String,
    val meaningfulAmount: Double = 0.01,
) {
    /**
     * True when enough of the dish was priced for the number to mean something:
     * at least half of the ingredients have a price and the result is not a
     * rounding artefact such as a pinch of salt.
     */
    val isRepresentative: Boolean
        get() = total >= meaningfulAmount && matchedIngredients * 2 >= totalIngredients
}
