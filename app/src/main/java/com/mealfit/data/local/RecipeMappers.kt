package com.mealfit.data.local

import com.mealfit.domain.model.Recipe
import com.mealfit.domain.model.RecipeIngredient

fun RecipeWithIngredients.toDomain(): Recipe = Recipe(
    id = recipe.id,
    name = recipe.name,
    category = recipe.category,
    area = recipe.area,
    instructions = recipe.instructions,
    imageUrl = recipe.imageUrl,
    tags = recipe.tags.split(',').map(String::trim).filter(String::isNotEmpty),
    ingredients = ingredients
        .sortedBy { it.position }
        .map { RecipeIngredient(name = it.name, measure = it.measure) },
)
