package com.mealfit.data.nutrition

import android.content.Context
import com.mealfit.domain.nutrition.NutritionEntry
import com.mealfit.domain.nutrition.NutritionFacts
import com.mealfit.domain.nutrition.NutritionTable
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * Loads the bundled nutrition reference once per process.
 * Values are per 100 g and are estimates for generic products.
 */
class NutritionRepository(
    private val context: Context,
    private val json: Json,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) {

    private val mutex = Mutex()

    @Volatile
    private var cached: NutritionTable? = null

    suspend fun table(): NutritionTable {
        cached?.let { return it }
        return mutex.withLock {
            cached ?: withContext(ioDispatcher) { readTable() }.also { cached = it }
        }
    }

    private fun readTable(): NutritionTable {
        val text = context.assets
            .open(ASSET_NAME)
            .bufferedReader()
            .use { it.readText() }
        return json.decodeFromString<NutritionJson>(text).toDomain()
    }

    private fun NutritionJson.toDomain(): NutritionTable = NutritionTable(
        entries = items.map { item ->
            NutritionEntry(
                name = item.name,
                aliases = item.aliases,
                per100g = NutritionFacts(
                    kcal = item.per100g.kcal,
                    protein = item.per100g.protein,
                    fat = item.per100g.fat,
                    carbs = item.per100g.carbs,
                    fiber = item.per100g.fiber,
                    sugar = item.per100g.sugar,
                    sodium = item.per100g.sodium,
                ),
            )
        },
        pieceWeights = pieceWeights,
        densities = densities,
    )

    private companion object {
        const val ASSET_NAME = "nutrition.json"
    }
}

@Serializable
private data class NutritionJson(
    @SerialName("items") val items: List<NutritionItemJson> = emptyList(),
    @SerialName("pieceWeights") val pieceWeights: Map<String, Double> = emptyMap(),
    @SerialName("densities") val densities: Map<String, Double> = emptyMap(),
)

@Serializable
private data class NutritionItemJson(
    @SerialName("name") val name: String,
    @SerialName("aliases") val aliases: List<String> = emptyList(),
    @SerialName("per100g") val per100g: Per100gJson = Per100gJson(),
)

@Serializable
private data class Per100gJson(
    @SerialName("kcal") val kcal: Double = 0.0,
    @SerialName("protein") val protein: Double = 0.0,
    @SerialName("fat") val fat: Double = 0.0,
    @SerialName("carbs") val carbs: Double = 0.0,
    @SerialName("fiber") val fiber: Double = 0.0,
    @SerialName("sugar") val sugar: Double = 0.0,
    @SerialName("sodium") val sodium: Double = 0.0,
)
