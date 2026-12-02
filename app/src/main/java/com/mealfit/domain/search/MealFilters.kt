package com.mealfit.domain.search

import com.mealfit.domain.matching.IngredientMatcher
import com.mealfit.domain.model.Recipe

enum class Diet {
    Any,
    Vegetarian,
    Vegan,
    ;

    fun allows(recipe: Recipe): Boolean {
        if (this == Any) return true
        val hasMeat = recipe.ingredients.any { ingredient ->
            MEAT.any { key -> IngredientMatcher.matches(key, ingredient.name) }
        }
        if (this == Vegetarian) return !hasMeat
        val hasAnimalProduct = hasMeat || recipe.ingredients.any { ingredient ->
            ANIMAL_PRODUCTS.any { key -> IngredientMatcher.matches(key, ingredient.name) }
        }
        return !hasAnimalProduct
    }

    private companion object {
        val MEAT = listOf(
            "chicken", "beef", "pork", "lamb", "fish", "salmon", "tuna", "shrimp",
            "prawn", "bacon", "ham", "sausage", "chorizo", "turkey", "duck", "anchovy",
        )
        val ANIMAL_PRODUCTS = listOf("milk", "butter", "cheese", "cream", "yogurt", "egg", "honey")
    }
}

data class MealFilters(
    val query: String = "",
    val cuisine: String? = null,
    val diet: Diet = Diet.Any,
    val maxCostPerServing: Double? = null,
) {
    val hasFilters: Boolean
        get() = cuisine != null || diet != Diet.Any || maxCostPerServing != null
}
