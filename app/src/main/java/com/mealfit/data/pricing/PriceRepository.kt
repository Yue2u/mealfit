package com.mealfit.data.pricing

import android.content.Context
import com.mealfit.domain.pricing.PriceEntry
import com.mealfit.domain.pricing.PriceTable
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * Loads the bundled price reference once per process.
 */
class PriceRepository(
    private val context: Context,
    private val json: Json,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) {

    private val mutex = Mutex()

    @Volatile
    private var cached: PriceTable? = null

    suspend fun table(): PriceTable {
        cached?.let { return it }
        return mutex.withLock {
            cached ?: withContext(ioDispatcher) { readTable() }.also { cached = it }
        }
    }

    private fun readTable(): PriceTable {
        val text = context.assets
            .open(ASSET_NAME)
            .bufferedReader()
            .use { it.readText() }
        return json.decodeFromString<PriceJson>(text).toDomain()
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
