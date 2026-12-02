package com.mealfit.domain.ai

import com.mealfit.domain.model.Recipe
import com.mealfit.domain.nutrition.RecipeNutrition
import com.mealfit.domain.pricing.RecipeCost
import java.util.Locale

/**
 * Qwen2.5 Instruct uses ChatML. MediaPipe does not apply a chat template, so
 * the prompt is wrapped explicitly.
 */
object ChefPrompt {

    fun system(language: String): String = if (language.lowercase().startsWith("ru")) {
        "Ты MealFit, краткий кулинарный помощник. Отвечай по-русски, 2–4 предложениями. " +
            "Используй только данные рецепта ниже. Не выдумывай калории, цены и время готовки; " +
            "если данных нет, скажи об этом."
    } else {
        "You are MealFit, a concise cooking assistant. Answer in English in 2-4 sentences. " +
            "Use only the recipe data below. Never invent calories, prices or cooking time; " +
            "if the data is missing, say so."
    }

    fun user(
        recipe: Recipe,
        nutrition: RecipeNutrition?,
        cost: RecipeCost?,
        question: String,
    ): String = buildString {
        append("Recipe: ").append(recipe.name).append('\n')
        recipe.category?.let { append("Category: ").append(it).append('\n') }
        recipe.area?.let { append("Cuisine: ").append(it).append('\n') }
        append("Ingredients:\n")
        recipe.ingredients.forEach { ingredient ->
            append("- ").append(ingredient.name)
            if (ingredient.measure.isNotBlank()) append(": ").append(ingredient.measure)
            append('\n')
        }
        if (nutrition != null) {
            val facts = nutrition.perServing
            append(
                String.format(
                    Locale.US,
                    "Per serving: %.0f kcal, protein %.1f g, fat %.1f g, carbs %.1f g " +
                        "(estimate for %d servings, based on %d of %d ingredients).\n",
                    facts.kcal,
                    facts.protein,
                    facts.fat,
                    facts.carbs,
                    nutrition.servings,
                    nutrition.matchedIngredients,
                    nutrition.totalIngredients,
                ),
            )
        } else {
            append("Per serving: nutrition estimate unavailable.\n")
        }
        if (cost != null) {
            append(
                String.format(
                    Locale.US,
                    "Estimated cost: %.2f %s per serving, %.2f %s total for %d servings.\n",
                    cost.perServing,
                    cost.currency,
                    cost.total,
                    cost.currency,
                    cost.servings,
                ),
            )
        } else {
            append("Estimated cost: unavailable.\n")
        }
        append("Instructions (truncated): ")
            .append(recipe.instructions.take(MAX_INSTRUCTIONS))
            .append('\n')
        append("Question: ").append(question)
    }

    fun build(system: String, user: String): String = buildString {
        append("<|im_start|>system\n").append(system).append("<|im_end|>\n")
        append("<|im_start|>user\n").append(user).append("<|im_end|>\n")
        append("<|im_start|>assistant\n")
    }

    private const val MAX_INSTRUCTIONS = 1200
}
