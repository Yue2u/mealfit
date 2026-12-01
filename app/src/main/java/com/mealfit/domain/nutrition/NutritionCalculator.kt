package com.mealfit.domain.nutrition

import com.mealfit.domain.model.Recipe

class NutritionCalculator {

    fun perServing(
        recipe: Recipe,
        table: NutritionTable,
        servings: Int = DEFAULT_SERVINGS,
    ): RecipeNutrition? {
        if (servings <= 0) return null
        var total = NutritionFacts()
        var matched = 0

        recipe.ingredients.forEach { ingredient ->
            val grams = MeasureParser.parse(ingredient.measure, ingredient.name, table) ?: return@forEach
            val facts = table.factsFor(ingredient.name) ?: return@forEach
            matched += 1
            total += facts * grams
        }

        if (matched == 0) return null

        val perServing = total / servings.toDouble()
        return RecipeNutrition(
            perServing = perServing,
            servings = servings,
            matchedIngredients = matched,
            totalIngredients = recipe.ingredients.size,
        )
    }

    private operator fun NutritionFacts.div(value: Double): NutritionFacts = NutritionFacts(
        kcal = kcal / value,
        protein = protein / value,
        fat = fat / value,
        carbs = carbs / value,
        fiber = fiber / value,
        sugar = sugar / value,
        sodium = sodium / value,
    )

    companion object {
        const val DEFAULT_SERVINGS = 4
    }
}
