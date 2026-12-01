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
    fun pricePerKg(ingredient: String): Double? = entries
        .firstOrNull { entry ->
            IngredientMatcher.matches(entry.name, ingredient) ||
                entry.aliases.any { IngredientMatcher.matches(it, ingredient) }
        }
        ?.pricePerKg

    /**
     * Converts the USD base table into a region: bundled exchange rate times
     * the local grocery price level. Values stay estimates, not quotes.
     */
    fun localized(region: Region): PriceTable = PriceTable(
        entries = entries.map { entry ->
            entry.copy(
                pricePerKg = entry.pricePerKg * region.currencyRate * region.priceFactor,
            )
        },
        currency = region.currency,
        meaningfulAmount = BASE_MEANINGFUL_AMOUNT * region.currencyRate * region.priceFactor,
    )

    private companion object {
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
