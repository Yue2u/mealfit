package com.mealfit.data.repository

import com.mealfit.data.local.dao.ShoppingDao
import com.mealfit.data.local.entity.ShoppingItemEntity
import com.mealfit.domain.model.RecipeIngredient
import com.mealfit.domain.model.ShoppingItem
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

class ShoppingRepository(
    private val dao: ShoppingDao,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) {

    fun observeItems(): Flow<List<ShoppingItem>> =
        dao.observeAll().map { items -> items.map { it.toDomain() } }

    /**
     * Adds missing recipe ingredients, skipping ones already on the list.
     * Returns how many rows were actually inserted.
     */
    suspend fun addIngredients(ingredients: List<RecipeIngredient>): Int =
        withContext(ioDispatcher) {
            var added = 0
            ingredients.forEach { ingredient ->
                val name = ingredient.name.trim()
                val normalized = normalizeProductName(name)
                if (normalized.isEmpty()) return@forEach
                val rowId = dao.insert(
                    ShoppingItemEntity(
                        name = name,
                        normalizedName = normalized,
                        quantity = ingredient.measure.trim(),
                        addedAt = System.currentTimeMillis(),
                    ),
                )
                if (rowId != -1L) added += 1
            }
            added
        }

    suspend fun setChecked(id: Long, checked: Boolean) =
        withContext(ioDispatcher) { dao.setChecked(id, checked) }

    suspend fun remove(id: Long) = withContext(ioDispatcher) { dao.deleteById(id) }

    suspend fun clearChecked() = withContext(ioDispatcher) { dao.deleteChecked() }

    suspend fun count(): Int = withContext(ioDispatcher) { dao.count() }

    private fun ShoppingItemEntity.toDomain(): ShoppingItem = ShoppingItem(
        id = id,
        name = name,
        quantity = quantity,
        checked = checked,
    )
}
