package com.mealfit.domain.nutrition

import com.mealfit.domain.matching.IngredientMatcher

data class NutritionFacts(
    val kcal: Double = 0.0,
    val protein: Double = 0.0,
    val fat: Double = 0.0,
    val carbs: Double = 0.0,
    val fiber: Double = 0.0,
    val sugar: Double = 0.0,
    val sodium: Double = 0.0,
) {
    operator fun times(grams: Double): NutritionFacts {
        val factor = grams / 100.0
        return NutritionFacts(
            kcal = kcal * factor,
            protein = protein * factor,
            fat = fat * factor,
            carbs = carbs * factor,
            fiber = fiber * factor,
            sugar = sugar * factor,
            sodium = sodium * factor,
        )
    }

    operator fun plus(other: NutritionFacts): NutritionFacts = NutritionFacts(
        kcal = kcal + other.kcal,
        protein = protein + other.protein,
        fat = fat + other.fat,
        carbs = carbs + other.carbs,
        fiber = fiber + other.fiber,
        sugar = sugar + other.sugar,
        sodium = sodium + other.sodium,
    )
}

data class NutritionEntry(
    val name: String,
    val aliases: List<String>,
    val per100g: NutritionFacts,
)

/**
 * Bundled nutrition reference: per-100g facts plus piece weights and densities
 * used to turn "1 cup" or "2 onions" into grams.
 */
class NutritionTable(
    val entries: List<NutritionEntry>,
    val pieceWeights: Map<String, Double> = emptyMap(),
    val densities: Map<String, Double> = emptyMap(),
) {
    fun factsFor(ingredient: String): NutritionFacts? = entries
        .firstOrNull { entry ->
            IngredientMatcher.matches(entry.name, ingredient) ||
                entry.aliases.any { IngredientMatcher.matches(it, ingredient) }
        }
        ?.per100g

    fun pieceWeight(ingredient: String): Double? =
        pieceWeights.entries
            .filter { IngredientMatcher.matches(it.key, ingredient) }
            .maxByOrNull { it.key.length }
            ?.value

    fun density(ingredient: String): Double? =
        densities.entries
            .filter { IngredientMatcher.matches(it.key, ingredient) }
            .maxByOrNull { it.key.length }
            ?.value
}

data class RecipeNutrition(
    val perServing: NutritionFacts,
    val servings: Int,
    val matchedIngredients: Int,
    val totalIngredients: Int,
)
