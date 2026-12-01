package com.mealfit.domain.pricing

import com.mealfit.domain.model.Recipe
import com.mealfit.domain.nutrition.MeasureParser
import com.mealfit.domain.nutrition.NutritionTable

/**
 * Turns ingredient measures into grams (through the shared [MeasureParser]) and
 * then prices them. Ingredients without a measure or a price are skipped and
 * reported in [RecipeCost.matchedIngredients], never guessed.
 */
class PriceCalculator {

    fun perServing(
        recipe: Recipe,
        prices: PriceTable,
        nutrition: NutritionTable,
        servings: Int = DEFAULT_SERVINGS,
    ): RecipeCost? {
        if (servings <= 0) return null
        var total = 0.0
        var matched = 0

        recipe.ingredients.forEach { ingredient ->
            val grams = MeasureParser.parse(ingredient.measure, ingredient.name, nutrition) ?: return@forEach
            val pricePerKg = prices.pricePerKg(ingredient.name) ?: return@forEach
            matched += 1
            total += grams / 1000.0 * pricePerKg
        }

        if (matched == 0) return null

        return RecipeCost(
            total = total,
            perServing = total / servings,
            servings = servings,
            matchedIngredients = matched,
            totalIngredients = recipe.ingredients.size,
            currency = prices.currency,
            meaningfulAmount = prices.meaningfulAmount,
        )
    }

    companion object {
        const val DEFAULT_SERVINGS = 4
    }
}
