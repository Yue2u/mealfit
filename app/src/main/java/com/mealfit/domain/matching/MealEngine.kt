package com.mealfit.domain.matching

import com.mealfit.domain.model.PantryItem
import com.mealfit.domain.model.Recipe
import com.mealfit.domain.model.RecipeIngredient

data class RankedRecipe(
    val recipe: Recipe,
    val have: List<RecipeIngredient>,
    val missing: List<RecipeIngredient>,
) {
    val total: Int get() = have.size + missing.size
    val coverage: Float get() = if (total == 0) 0f else have.size.toFloat() / total
}

/**
 * Ranks recipes by how much of them is already in the pantry.
 * Budget, cooking time and nutrition join the score in later stages.
 */
class MealEngine {

    fun rank(
        recipes: List<Recipe>,
        pantry: List<PantryItem>,
        onlyWithMatches: Boolean = false,
    ): List<RankedRecipe> {
        val pantryNames = pantry.map { it.name }
        val ranked = recipes.map { recipe -> rankOne(recipe, pantryNames) }
        val filtered = if (onlyWithMatches) ranked.filter { it.have.isNotEmpty() } else ranked
        return filtered.sortedWith(recipeComparator)
    }

    fun rankOne(recipe: Recipe, pantryNames: List<String>): RankedRecipe {
        val (have, missing) = recipe.ingredients.partition { ingredient ->
            pantryNames.any { pantryName -> IngredientMatcher.matches(pantryName, ingredient.name) }
        }
        return RankedRecipe(recipe = recipe, have = have, missing = missing)
    }

    private companion object {
        val recipeComparator: Comparator<RankedRecipe> = compareByDescending<RankedRecipe> { it.coverage }
            .thenBy { it.missing.size }
            .thenBy { it.recipe.name.lowercase() }
    }
}
