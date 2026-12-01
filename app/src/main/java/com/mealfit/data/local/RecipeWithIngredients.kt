package com.mealfit.data.local

import androidx.room.Embedded
import androidx.room.Relation
import com.mealfit.data.local.entity.RecipeEntity
import com.mealfit.data.local.entity.RecipeIngredientEntity

data class RecipeWithIngredients(
    @Embedded val recipe: RecipeEntity,
    @Relation(
        parentColumn = "id",
        entityColumn = "recipeId",
    )
    val ingredients: List<RecipeIngredientEntity>,
)
