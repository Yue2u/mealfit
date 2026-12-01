package com.mealfit.data.network

import com.mealfit.domain.model.Recipe
import com.mealfit.domain.model.RecipeIngredient
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive

private const val MAX_INGREDIENTS = 20

fun JsonObject.toRecipe(): Recipe? {
    val id = text("idMeal") ?: return null
    val name = text("strMeal") ?: return null

    return Recipe(
        id = id,
        name = name,
        category = text("strCategory")?.takeIf { it.isNotBlank() },
        area = text("strArea")?.takeIf { it.isNotBlank() },
        instructions = text("strInstructions").orEmpty(),
        imageUrl = text("strMealThumb")?.takeIf { it.isNotBlank() },
        tags = text("strTags")
            ?.split(',')
            ?.map(String::trim)
            ?.filter(String::isNotEmpty)
            .orEmpty(),
        ingredients = parseIngredients(),
    )
}

private fun JsonObject.parseIngredients(): List<RecipeIngredient> = buildList {
    for (index in 1..MAX_INGREDIENTS) {
        val ingredient = text("strIngredient$index")
            ?.takeIf { it.isNotBlank() && it != "null" }
            ?: continue
        add(
            RecipeIngredient(
                name = ingredient,
                measure = text("strMeasure$index").orEmpty().trim(),
            ),
        )
    }
}

private fun JsonObject.text(key: String): String? =
    this[key]?.jsonPrimitive?.contentOrNull?.trim()
