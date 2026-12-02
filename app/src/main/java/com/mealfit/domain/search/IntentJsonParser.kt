package com.mealfit.domain.search

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/**
 * Parses the small JSON object produced by FunctionGemma and merges it with the
 * deterministic result. Pure code so the model's weak spots can be tested.
 */
class IntentJsonParser(
    private val json: Json = Json { ignoreUnknownKeys = true },
) {

    fun parse(raw: String, fallback: MealFilters): MealFilters? {
        val start = raw.indexOf('{')
        val end = raw.lastIndexOf('}')
        if (start < 0 || end <= start) return null
        val body = raw.substring(start, end + 1)
        val objectValue = runCatching { json.parseToJsonElement(body).jsonObject }.getOrNull()
            ?: return null
        return objectValue.toFilters(fallback)
    }

    private fun JsonObject.toFilters(fallback: MealFilters): MealFilters {
        val modelQuery = string("query")?.takeIf { it.isNotBlank() }
        // Keep the dish words the heuristic already isolated; the model is
        // mainly here to add filters, not to rewrite the search.
        val query = fallback.query.ifBlank { modelQuery.orEmpty() }
        // The heuristic is precise for values it already recognised; the model
        // only fills gaps and never overrides a recognised cuisine or diet.
        val cuisine = fallback.cuisine ?: string("cuisine")
            ?.takeIf { value -> SUPPORTED_CUISINES.any { it.equals(value, ignoreCase = true) } }
        val modelDiet = string("diet")?.let { value ->
            Diet.entries.firstOrNull { it.name.equals(value, ignoreCase = true) }
        } ?: Diet.Any
        val mentionsMeat = MEAT_WORDS.any { word ->
            query.contains(word, ignoreCase = true)
        }
        val diet = when {
            fallback.diet != Diet.Any -> fallback.diet
            mentionsMeat -> Diet.Any
            else -> modelDiet
        }
        return MealFilters(
            query = query,
            cuisine = cuisine,
            diet = diet,
            maxCostPerServing = fallback.maxCostPerServing ?: number("maxCost"),
            maxMinutes = fallback.maxMinutes ?: integer("maxMinutes"),
            maxKcalPerServing = fallback.maxKcalPerServing ?: integer("maxKcal"),
            minProteinPerServing = fallback.minProteinPerServing ?: number("minProtein"),
        )
    }

    private fun JsonObject.string(key: String): String? = runCatching {
        this[key]?.jsonPrimitive?.content?.takeIf { it.isNotBlank() && it != "null" }
    }.getOrNull()

    private fun JsonObject.number(key: String): Double? = runCatching {
        val primitive = this[key]?.jsonPrimitive ?: return null
        primitive.doubleOrNull ?: primitive.content.replace(',', '.').toDoubleOrNull()
    }.getOrNull()

    private fun JsonObject.integer(key: String): Int? = runCatching {
        val primitive = this[key]?.jsonPrimitive ?: return null
        primitive.intOrNull ?: primitive.content.toDoubleOrNull()?.toInt()
    }.getOrNull()

    companion object {
        private val MEAT_WORDS = listOf(
            "chicken", "beef", "pork", "lamb", "fish", "salmon", "tuna", "shrimp",
            "prawn", "turkey", "duck", "bacon", "ham", "sausage", "meat",
        )

        val SUPPORTED_CUISINES = listOf(
            "Italian", "French", "Japanese", "Chinese", "Indian", "Mexican", "Thai",
            "Greek", "Spanish", "Turkish", "American", "British", "Irish", "Russian",
            "Ukrainian", "Polish", "Portuguese", "Moroccan", "Tunisian", "Egyptian",
            "Croatian", "Dutch", "Jamaican", "Kenyan", "Malaysian", "Filipino",
            "Vietnamese", "Canadian",
        )
    }
}
