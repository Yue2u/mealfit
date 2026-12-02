package com.mealfit.domain.search

import com.mealfit.domain.matching.IngredientMatcher
import com.mealfit.domain.model.Recipe

/**
 * Allergens are matched against recipe ingredient names with the same
 * deterministic matcher used everywhere else. English names come from
 * TheMealDB; the aliases cover common wording.
 */
enum class Allergen(internal val keywords: List<String>) {
    Gluten(listOf("flour", "bread", "pasta", "noodle", "wheat", "barley", "couscous", "cracker", "biscuit")),
    Dairy(listOf("milk", "cheese", "butter", "cream", "yogurt", "yoghurt")),
    Eggs(listOf("egg")),
    Nuts(listOf("almond", "peanut", "walnut", "cashew", "pistachio", "hazelnut", "pecan")),
    Fish(listOf("fish", "salmon", "tuna", "cod", "anchovy", "sardine", "trout")),
    Shellfish(listOf("shrimp", "prawn", "crab", "lobster", "mussel", "oyster", "squid")),
    Soy(listOf("soy", "tofu", "tempeh", "edamame")),
    ;

    fun matches(recipe: Recipe): Boolean = recipe.ingredients.any { ingredient ->
        val tokens = IngredientMatcher.tokens(ingredient.name)
        keywords.any { keyword -> keyword in tokens }
    }
}

enum class UnitSystem {
    Metric,
    Imperial,
}

/**
 * The user's standing food rules. A natural-language diet in a search query
 * overrides [diet]; allergies always apply.
 */
data class DietaryRules(
    val diet: Diet = Diet.Any,
    val allergies: Set<Allergen> = emptySet(),
) {
    fun allows(recipe: Recipe): Boolean =
        diet.allows(recipe) && allergies.none { it.matches(recipe) }
}
