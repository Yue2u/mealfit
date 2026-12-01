package com.mealfit.data.repository

import com.mealfit.data.local.dao.PantryDao
import com.mealfit.data.local.entity.PantryItemEntity
import com.mealfit.domain.model.PantryItem
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

/**
 * Canonical form of a pantry entry, so "Chicken", " chicken " and "CHICKEN"
 * are treated as the same product.
 */
fun normalizeProductName(raw: String): String =
    raw.trim().lowercase().replace(Regex("\\s+"), " ")

enum class AddPantryItemResult {
    Added,
    AlreadyExists,
    Blank,
}

class PantryRepository(
    private val dao: PantryDao,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) {

    fun observeItems(): Flow<List<PantryItem>> =
        dao.observeAll().map { items -> items.map { it.toDomain() } }

    suspend fun addItem(rawName: String, quantity: String = ""): AddPantryItemResult =
        withContext(ioDispatcher) {
            val name = rawName.trim()
            val normalized = normalizeProductName(name)
            if (normalized.isEmpty()) return@withContext AddPantryItemResult.Blank
            if (dao.findByName(normalized) != null) {
                return@withContext AddPantryItemResult.AlreadyExists
            }
            dao.insert(
                PantryItemEntity(
                    name = name,
                    normalizedName = normalized,
                    quantity = quantity.trim(),
                    addedAt = System.currentTimeMillis(),
                ),
            )
            AddPantryItemResult.Added
        }

    suspend fun removeItem(id: Long) = withContext(ioDispatcher) { dao.deleteById(id) }

    suspend fun count(): Int = withContext(ioDispatcher) { dao.count() }

    private fun PantryItemEntity.toDomain(): PantryItem = PantryItem(
        id = id,
        name = name,
        quantity = quantity,
    )
}
