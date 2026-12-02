package com.mealfit.data.pricing

import android.content.Context
import com.mealfit.domain.pricing.CurrencyRates
import com.mealfit.domain.pricing.PriceEntry
import com.mealfit.domain.pricing.PriceTable
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.IOException

/**
 * Loads the bundled price reference once per process and keeps an optional
 * cache of live currency rates. Prices per kilogram stay bundled (open food
 * price APIs are too sparse per ingredient), while the currency rate can be
 * refreshed so budgets do not drift with the exchange rate.
 */
class PriceRepository(
    private val context: Context,
    private val json: Json,
    private val client: OkHttpClient,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) {

    private val mutex = Mutex()
    private val ratesFile = File(context.applicationContext.filesDir, "pricing/rates.json")

    @Volatile
    private var cached: PriceTable? = null

    private val _rates = MutableStateFlow(readCachedRates())
    val rates: StateFlow<CurrencyRates?> = _rates.asStateFlow()

    suspend fun table(): PriceTable {
        cached?.let { return it }
        return mutex.withLock {
            cached ?: withContext(ioDispatcher) { readTable() }.also { cached = it }
        }
    }

    /**
     * Fetches daily reference rates (ECB-style, includes RUB) and caches them.
     * On failure the previous cache and the bundled regional rates stay in use.
     */
    suspend fun refreshRates(): Result<CurrencyRates> = withContext(ioDispatcher) {
        runCatching {
            val request = Request.Builder().url(RATES_URL).build()
            val body = client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) throw IOException("HTTP ${response.code}")
                response.body?.string() ?: throw IOException("Empty response")
            }
            val parsed = json.decodeFromString<RatesResponse>(body)
            if (parsed.result != null && parsed.result != "success") {
                throw IOException("Rate provider returned ${parsed.result}")
            }
            if (parsed.rates.isEmpty()) throw IOException("No rates in response")
            val fetchedAt = System.currentTimeMillis()
            val rates = CurrencyRates(
                base = parsed.base,
                fetchedAtEpochMillis = fetchedAt,
                source = SOURCE,
                rates = parsed.rates,
            )
            writeCache(rates)
            _rates.value = rates
            rates
        }
    }

    private fun readTable(): PriceTable {
        val text = context.assets
            .open(ASSET_NAME)
            .bufferedReader()
            .use { it.readText() }
        return json.decodeFromString<PriceJson>(text).toDomain()
    }

    private fun readCachedRates(): CurrencyRates? = runCatching {
        if (!ratesFile.isFile) return null
        val cache = json.decodeFromString<RatesCache>(ratesFile.readText())
        if (cache.rates.isEmpty()) null
        else CurrencyRates(
            base = cache.base,
            fetchedAtEpochMillis = cache.fetchedAt,
            source = cache.source,
            rates = cache.rates,
        )
    }.getOrNull()

    private fun writeCache(rates: CurrencyRates) {
        ratesFile.parentFile?.mkdirs()
        val temp = File(ratesFile.parentFile, "${ratesFile.name}.tmp")
        temp.writeText(
            json.encodeToString(
                RatesCache(
                    base = rates.base,
                    fetchedAt = rates.fetchedAtEpochMillis,
                    source = rates.source,
                    rates = rates.rates,
                ),
            ),
        )
        if (ratesFile.exists()) ratesFile.delete()
        if (!temp.renameTo(ratesFile)) throw IOException("Cannot cache rates")
    }

    private fun PriceJson.toDomain(): PriceTable = PriceTable(
        entries = items.map { item ->
            PriceEntry(
                name = item.name,
                aliases = item.aliases,
                pricePerKg = item.pricePerKg,
            )
        },
        currency = currency,
    )

    private companion object {
        const val ASSET_NAME = "prices.json"
        const val RATES_URL = "https://open.er-api.com/v6/latest/USD"
        const val SOURCE = "open.er-api.com"
    }
}

@Serializable
private data class PriceJson(
    @SerialName("items") val items: List<PriceItemJson> = emptyList(),
    @SerialName("currency") val currency: String = "USD",
)

@Serializable
private data class PriceItemJson(
    @SerialName("name") val name: String,
    @SerialName("aliases") val aliases: List<String> = emptyList(),
    @SerialName("pricePerKg") val pricePerKg: Double,
)

@Serializable
private data class RatesResponse(
    @SerialName("result") val result: String? = null,
    @SerialName("base_code") val base: String = "USD",
    @SerialName("time_last_update_unix") val updatedAt: Long = 0,
    @SerialName("rates") val rates: Map<String, Double> = emptyMap(),
)

@Serializable
private data class RatesCache(
    @SerialName("base") val base: String = "USD",
    @SerialName("fetchedAt") val fetchedAt: Long = 0,
    @SerialName("source") val source: String = "",
    @SerialName("rates") val rates: Map<String, Double> = emptyMap(),
)
