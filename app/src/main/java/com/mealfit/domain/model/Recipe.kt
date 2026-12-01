package com.mealfit.domain.model

data class Recipe(
    val id: String,
    val name: String,
    val category: String?,
    val area: String?,
    val instructions: String,
    val imageUrl: String?,
    val tags: List<String>,
    val ingredients: List<RecipeIngredient>,
)

data class RecipeIngredient(
    val name: String,
    val measure: String,
)
