package com.mealfit.domain.matching

import com.mealfit.domain.model.PantryItem
import com.mealfit.domain.model.Recipe
import com.mealfit.domain.model.RecipeIngredient
import com.mealfit.domain.search.FoodLexicon

data class RankedRecipe(
    val recipe: Recipe,
    val have: List<RecipeIngredient>,
    val missing: List<RecipeIngredient>,
    val costPerServing: Double? = null,
) {
    val total: Int get() = have.size + missing.size
    val coverage: Float get() = if (total == 0) 0f else have.size.toFloat() / total
}

/**
 * Ranks recipes by how much of them is already in the pantry.
 * An optional budget keeps only recipes whose known per-serving cost fits;
 * recipes with an unknown cost are dropped when a budget is active.
 */
class MealEngine {

    fun rank(
        recipes: List<Recipe>,
        pantry: List<PantryItem>,
        onlyWithMatches: Boolean = false,
        budgetPerServing: Double? = null,
        costFor: (Recipe) -> Double? = { null },
        extraNames: Set<String> = emptySet(),
    ): List<RankedRecipe> {
        val pantryNames = pantry.map { it.name }
        val ranked = recipes.map { recipe ->
            rankOne(recipe, pantryNames, costFor(recipe), extraNames)
        }
        val filtered = ranked
            .filter { !onlyWithMatches || it.have.isNotEmpty() }
            .filter { rankedRecipe ->
                budgetPerServing == null || rankedRecipe.costPerServing?.let { it <= budgetPerServing } == true
            }
        return filtered.sortedWith(recipeComparator)
    }

    fun rankOne(
        recipe: Recipe,
        pantryNames: List<String>,
        costPerServing: Double? = null,
        extraNames: Set<String> = emptySet(),
    ): RankedRecipe {
        val names = (pantryNames + extraNames).flatMap { name ->
            listOf(name) + FoodLexicon.englishVariants(name)
        }
        val (have, missing) = recipe.ingredients.partition { ingredient ->
            names.any { pantryName ->
                IngredientMatcher.matches(pantryName, ingredient.name)
            } || extraNames.any { alias ->
                IngredientMatcher.matchesAlias(alias, ingredient.name)
            }
        }
        return RankedRecipe(
            recipe = recipe,
            have = have,
            missing = missing,
            costPerServing = costPerServing,
        )
    }

    private companion object {
        val recipeComparator: Comparator<RankedRecipe> = compareByDescending<RankedRecipe> { it.coverage }
            .thenBy { it.missing.size }
            .thenBy { it.costPerServing ?: Double.MAX_VALUE }
            .thenBy { it.recipe.name.lowercase() }
    }
}
