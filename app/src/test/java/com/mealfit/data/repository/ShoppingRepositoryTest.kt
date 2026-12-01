package com.mealfit.data.repository

import com.mealfit.data.local.dao.ShoppingDao
import com.mealfit.data.local.entity.ShoppingItemEntity
import com.mealfit.domain.model.RecipeIngredient
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ShoppingRepositoryTest {

    private val dao = FakeShoppingDao()
    private val repository = ShoppingRepository(dao, UnconfinedTestDispatcher())

    @Test
    fun `adds missing ingredients with their measures`() = runTest {
        val added = repository.addIngredients(
            listOf(
                RecipeIngredient("Carrots", "2"),
                RecipeIngredient("Turmeric", "1 tsp"),
            ),
        )

        assertEquals(2, added)
        assertEquals(2, dao.items.size)
        assertEquals("1 tsp", dao.items.single { it.name == "Turmeric" }.quantity)
    }

    @Test
    fun `skips duplicates regardless of case`() = runTest {
        repository.addIngredients(listOf(RecipeIngredient("Carrots", "2")))

        val added = repository.addIngredients(listOf(RecipeIngredient("carrots", "3")))

        assertEquals(0, added)
        assertEquals(1, dao.items.size)
    }

    @Test
    fun `ignores blank ingredient names`() = runTest {
        val added = repository.addIngredients(listOf(RecipeIngredient("   ", "1")))

        assertEquals(0, added)
        assertTrue(dao.items.isEmpty())
    }

    @Test
    fun `toggles checked and clears checked items`() = runTest {
        repository.addIngredients(listOf(RecipeIngredient("Salt", "Pinch")))
        val id = dao.items.single().id

        repository.setChecked(id, true)
        assertTrue(dao.items.single().checked)

        repository.clearChecked()
        assertTrue(dao.items.isEmpty())
    }

    private class FakeShoppingDao : ShoppingDao {
        val items = mutableListOf<ShoppingItemEntity>()
        private var nextId = 1L

        override fun observeAll(): Flow<List<ShoppingItemEntity>> = flowOf(items.toList())

        override suspend fun insert(item: ShoppingItemEntity): Long {
            if (items.any { it.normalizedName == item.normalizedName }) return -1L
            val stored = item.copy(id = nextId++)
            items += stored
            return stored.id
        }

        override suspend fun setChecked(id: Long, checked: Boolean) {
            val index = items.indexOfFirst { it.id == id }
            if (index >= 0) items[index] = items[index].copy(checked = checked)
        }

        override suspend fun deleteById(id: Long) {
            items.removeAll { it.id == id }
        }

        override suspend fun deleteChecked() {
            items.removeAll { it.checked }
        }

        override suspend fun count(): Int = items.size
    }
}
