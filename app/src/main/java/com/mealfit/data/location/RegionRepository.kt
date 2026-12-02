package com.mealfit.data.location

import android.content.Context
import com.mealfit.domain.location.Region
import com.mealfit.domain.location.RegionCatalog
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * Loads the bundled region catalogue once per process. Each region carries the
 * currency and the multiplier that turns the USD price table into local prices.
 */
class RegionRepository(
    private val context: Context,
    private val json: Json,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) {

    private val mutex = Mutex()

    @Volatile
    private var cached: RegionCatalog? = null

    suspend fun catalog(): RegionCatalog {
        cached?.let { return it }
        return mutex.withLock {
            cached ?: withContext(ioDispatcher) { readCatalog() }.also { cached = it }
        }
    }

    private fun readCatalog(): RegionCatalog {
        val text = runCatching {
            context.assets.open(ASSET_NAME).bufferedReader().use { it.readText() }
        }.getOrNull() ?: return fallback()
        val regions = runCatching {
            json.decodeFromString<RegionsJson>(text).regions
                .filter { it.currencyRate > 0 && it.priceFactor > 0 && it.cities.isNotEmpty() }
                .map { it.toDomain() }
        }.getOrNull().orEmpty()
        return if (regions.isEmpty()) fallback() else RegionCatalog(regions)
    }

    private fun RegionJson.toDomain(): Region = Region(
        code = code,
        currency = currency,
        currencyRate = currencyRate,
        priceFactor = priceFactor,
        defaultCity = defaultCity,
        cities = cities,
        countries = countries.map { it.uppercase() }.toSet(),
        defaultWeeklyBudget = defaultWeeklyBudget,
    )

    private fun fallback(): RegionCatalog = RegionCatalog(
        listOf(
            Region(
                code = "US",
                currency = "USD",
                currencyRate = 1.0,
                priceFactor = 1.0,
                defaultCity = "New York",
                cities = listOf("New York"),
                countries = setOf("US"),
                defaultWeeklyBudget = 70.0,
            ),
        ),
    )

    private companion object {
        const val ASSET_NAME = "regions.json"
    }
}

@Serializable
private data class RegionsJson(
    @SerialName("regions") val regions: List<RegionJson> = emptyList(),
)

@Serializable
private data class RegionJson(
    @SerialName("code") val code: String,
    @SerialName("currency") val currency: String,
    @SerialName("currencyRate") val currencyRate: Double,
    @SerialName("priceFactor") val priceFactor: Double,
    @SerialName("defaultCity") val defaultCity: String,
    @SerialName("cities") val cities: List<String> = emptyList(),
    @SerialName("countries") val countries: List<String> = emptyList(),
    @SerialName("defaultWeeklyBudget") val defaultWeeklyBudget: Double = 70.0,
)
