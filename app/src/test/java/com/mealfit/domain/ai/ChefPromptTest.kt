package com.mealfit.domain.ai

import com.mealfit.domain.model.Recipe
import com.mealfit.domain.model.RecipeIngredient
import com.mealfit.domain.nutrition.NutritionFacts
import com.mealfit.domain.nutrition.RecipeNutrition
import com.mealfit.domain.pricing.RecipeCost
import org.junit.Assert.assertTrue
import org.junit.Test

class ChefPromptTest {

    private val recipe = Recipe(
        id = "1",
        name = "Pancakes",
        category = "Dessert",
        area = "American",
        instructions = "Mix everything and fry.",
        imageUrl = null,
        tags = emptyList(),
        ingredients = listOf(RecipeIngredient("flour", "200g")),
    )

    @Test
    fun `wraps the prompt in Qwen chat markers`() {
        val prompt = ChefPrompt.build(
            system = ChefPrompt.system("en"),
            user = ChefPrompt.user(
                recipe = recipe,
                nutrition = RecipeNutrition(
                    perServing = NutritionFacts(kcal = 300.0, protein = 8.0, fat = 6.0, carbs = 50.0),
                    servings = 4,
                    matchedIngredients = 1,
                    totalIngredients = 1,
                ),
                cost = RecipeCost(
                    total = 2.0,
                    perServing = 0.5,
                    servings = 4,
                    matchedIngredients = 1,
                    totalIngredients = 1,
                    currency = "USD",
                ),
                question = "Can I use less sugar?",
            ),
        )

        assertTrue(prompt.contains("<|im_start|>system"))
        assertTrue(prompt.contains("<|im_start|>user"))
        assertTrue(prompt.endsWith("<|im_start|>assistant\n"))
        assertTrue(prompt.contains("Pancakes"))
        assertTrue(prompt.contains("Can I use less sugar?"))
        assertTrue(prompt.contains("300 kcal") || prompt.contains("300"))
    }

    @Test
    fun `keeps the answer language in the system instruction`() {
        assertTrue(ChefPrompt.system("ru").contains("по-русски"))
        assertTrue(ChefPrompt.system("en").contains("English"))
    }
}
