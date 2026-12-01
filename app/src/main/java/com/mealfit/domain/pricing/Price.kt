package com.mealfit.domain.pricing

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
) {
    fun pricePerKg(ingredient: String): Double? = entries
        .firstOrNull { entry ->
            IngredientMatcher.matches(entry.name, ingredient) ||
                entry.aliases.any { IngredientMatcher.matches(it, ingredient) }
        }
        ?.pricePerKg
}

data class RecipeCost(
    val total: Double,
    val perServing: Double,
    val servings: Int,
    val matchedIngredients: Int,
    val totalIngredients: Int,
    val currency: String,
) {
    /**
     * True when enough of the dish was priced for the number to mean something:
     * at least half of the ingredients have a price and the result is not a
     * rounding artefact such as a pinch of salt.
     */
    val isRepresentative: Boolean
        get() = total >= MIN_TOTAL && matchedIngredients * 2 >= totalIngredients

    private companion object {
        const val MIN_TOTAL = 0.01
    }
}
