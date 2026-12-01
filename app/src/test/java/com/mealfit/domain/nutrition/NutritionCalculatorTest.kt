package com.mealfit.domain.nutrition

import com.mealfit.domain.model.Recipe
import com.mealfit.domain.model.RecipeIngredient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class NutritionCalculatorTest {

    private val table = NutritionTable(
        entries = listOf(
            NutritionEntry("chicken", emptyList(), NutritionFacts(kcal = 165.0, protein = 31.0, fat = 3.6, carbs = 0.0)),
            NutritionEntry("rice", emptyList(), NutritionFacts(kcal = 365.0, protein = 7.0, fat = 0.7, carbs = 80.0)),
        ),
    )

    private val calculator = NutritionCalculator()

    @Test
    fun `sums ingredients and divides by servings`() {
        val recipe = recipe(
            RecipeIngredient("chicken", "100g"),
            RecipeIngredient("rice", "100g"),
        )

        val result = requireNotNull(calculator.perServing(recipe, table, servings = 4))

        assertEquals(132.5, result.perServing.kcal, 0.01)
        assertEquals(9.5, result.perServing.protein, 0.01)
        assertEquals(2, result.matchedIngredients)
        assertEquals(2, result.totalIngredients)
    }

    @Test
    fun `skips ingredients without measures or nutrition data`() {
        val recipe = recipe(
            RecipeIngredient("chicken", "200g"),
            RecipeIngredient("mystery spice", "1 tsp"),
            RecipeIngredient("rice", "to taste"),
        )

        val result = requireNotNull(calculator.perServing(recipe, table, servings = 2))

        assertEquals(165.0, result.perServing.kcal, 0.01)
        assertEquals(1, result.matchedIngredients)
        assertEquals(3, result.totalIngredients)
    }

    @Test
    fun `returns null when nothing could be matched`() {
        val recipe = recipe(RecipeIngredient("mystery spice", "1 tsp"))

        assertNull(calculator.perServing(recipe, table))
    }

    private fun recipe(vararg ingredients: RecipeIngredient) = Recipe(
        id = "1",
        name = "Test",
        category = null,
        area = null,
        instructions = "",
        imageUrl = null,
        tags = emptyList(),
        ingredients = ingredients.toList(),
    )
}
