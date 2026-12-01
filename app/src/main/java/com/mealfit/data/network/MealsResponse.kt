package com.mealfit.data.network

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject

/**
 * TheMealDB returns flat objects with `strIngredient1..20` / `strMeasure1..20`,
 * so meals are decoded as raw JSON objects and mapped explicitly.
 */
@Serializable
data class MealsResponse(
    @SerialName("meals") val meals: List<JsonObject>? = null,
)
