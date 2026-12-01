package com.mealfit.domain.pricing

import com.mealfit.domain.model.Recipe
import com.mealfit.domain.model.RecipeIngredient
import com.mealfit.domain.nutrition.NutritionEntry
import com.mealfit.domain.nutrition.NutritionFacts
import com.mealfit.domain.nutrition.NutritionTable
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test

class PriceCalculatorTest {

    private val nutrition = NutritionTable(
        entries = listOf(
            NutritionEntry("chicken", emptyList(), NutritionFacts(kcal = 165.0)),
            NutritionEntry("rice", emptyList(), NutritionFacts(kcal = 365.0)),
        ),
        pieceWeights = mapOf("egg" to 50.0),
    )

    private val prices = PriceTable(
        entries = listOf(
            PriceEntry("chicken", pricePerKg = 10.0),
            PriceEntry("rice", pricePerKg = 2.0),
            PriceEntry("egg", pricePerKg = 6.0),
        ),
    )

    private val calculator = PriceCalculator()

    @Test
    fun `prices grams and divides by servings`() {
        val recipe = recipe(
            RecipeIngredient("chicken", "400g"),
            RecipeIngredient("rice", "200g"),
        )

        val cost = requireNotNull(calculator.perServing(recipe, prices, nutrition, servings = 4))

        assertEquals(4.4, cost.total, 0.001)
        assertEquals(1.1, cost.perServing, 0.001)
        assertEquals(2, cost.matchedIngredients)
        assertEquals("USD", cost.currency)
    }

    @Test
    fun `prices piece-based measures through piece weights`() {
        val recipe = recipe(RecipeIngredient("eggs", "2"))

        val cost = requireNotNull(calculator.perServing(recipe, prices, nutrition, servings = 4))

        assertEquals(0.6, cost.total, 0.001)
        assertEquals(0.15, cost.perServing, 0.001)
    }

    @Test
    fun `skips ingredients without a known price`() {
        val recipe = recipe(
            RecipeIngredient("chicken", "100g"),
            RecipeIngredient("mystery spice", "1 tsp"),
        )

        val cost = requireNotNull(calculator.perServing(recipe, prices, nutrition, servings = 1))

        assertEquals(1.0, cost.total, 0.001)
        assertEquals(1, cost.matchedIngredients)
        assertEquals(2, cost.totalIngredients)
    }

    @Test
    fun `returns null when nothing could be priced`() {
        val recipe = recipe(RecipeIngredient("mystery spice", "1 tsp"))

        assertNull(calculator.perServing(recipe, prices, nutrition))
    }

    @Test
    fun `marks a price based on a minority of ingredients as not representative`() {
        val recipe = recipe(
            RecipeIngredient("chicken", "100g"),
            RecipeIngredient("mystery spice", "1 tsp"),
            RecipeIngredient("unknown herb", "1 tsp"),
        )

        val cost = requireNotNull(calculator.perServing(recipe, prices, nutrition))

        assertEquals(1, cost.matchedIngredients)
        assertEquals(3, cost.totalIngredients)
        assertFalse(cost.isRepresentative)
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
