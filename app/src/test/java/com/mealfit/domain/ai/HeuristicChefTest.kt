package com.mealfit.domain.ai

import com.mealfit.domain.model.Recipe
import com.mealfit.domain.model.RecipeIngredient
import com.mealfit.domain.nutrition.NutritionFacts
import com.mealfit.domain.nutrition.RecipeNutrition
import com.mealfit.domain.pricing.RecipeCost
import org.junit.Assert.assertTrue
import org.junit.Test

class HeuristicChefTest {

    private val chef = HeuristicChef()
    private val recipe = Recipe(
        id = "1",
        name = "Omelette",
        category = "Breakfast",
        area = null,
        instructions = "",
        imageUrl = null,
        tags = emptyList(),
        ingredients = listOf(
            RecipeIngredient("eggs", "3"),
            RecipeIngredient("milk", "50ml"),
        ),
    )
    private val nutrition = RecipeNutrition(
        perServing = NutritionFacts(kcal = 320.0, protein = 20.5, fat = 22.0, carbs = 4.0),
        servings = 2,
        matchedIngredients = 2,
        totalIngredients = 2,
    )
    private val cost = RecipeCost(
        total = 2.4,
        perServing = 1.2,
        servings = 2,
        matchedIngredients = 2,
        totalIngredients = 2,
        currency = "USD",
    )

    @Test
    fun `suggests a substitution in English`() {
        val answer = chef.answer(recipe, nutrition, cost, "Can I replace the eggs?", "en")

        assertTrue(answer.contains("eggs"))
        assertTrue(answer.contains("yogurt") || answer.contains("banana") || answer.contains("tofu"))
    }

    @Test
    fun `suggests a substitution in Russian`() {
        val answer = chef.answer(recipe, nutrition, cost, "Чем заменить молоко?", "ru")

        assertTrue(answer.contains("молоко"))
        assertTrue(answer.contains("растительное") || answer.contains("вода"))
    }

    @Test
    fun `reports per-serving macros without inventing numbers`() {
        val answer = chef.answer(recipe, nutrition, cost, "How many calories?", "en")

        assertTrue(answer.contains("320"))
        assertTrue(answer.contains("20.5") || answer.contains("20,5"))
        assertTrue(answer.contains("protein"))
    }

    @Test
    fun `reports estimated cost`() {
        val answer = chef.answer(recipe, nutrition, cost, "How much does it cost?", "en")

        assertTrue(answer.contains("$1.20") || answer.contains("1.20"))
        assertTrue(answer.contains("estimate"))
    }

    @Test
    fun `admits missing nutrition instead of guessing`() {
        val answer = chef.answer(recipe, nutrition = null, cost = null, question = "How many kcal?", language = "en")

        assertTrue(answer.contains("no nutrition estimate") || answer.contains("There is no"))
    }

    @Test
    fun `summarises the recipe by default`() {
        val answer = chef.answer(recipe, nutrition, cost, "Tell me about this dish", "en")

        assertTrue(answer.contains("Omelette"))
        assertTrue(answer.contains("2 ingredients"))
    }
}
