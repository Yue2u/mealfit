package com.mealfit.data.repository

import com.mealfit.data.local.dao.PantryDao
import com.mealfit.data.local.entity.PantryItemEntity
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class PantryRepositoryTest {

    private val dao = FakePantryDao()
    private val repository = PantryRepository(dao, UnconfinedTestDispatcher())

    @Test
    fun `normalises casing and whitespace`() {
        assertEquals("chicken breast", normalizeProductName("  Chicken   Breast "))
        assertEquals("яйца", normalizeProductName("ЯЙЦА "))
    }

    @Test
    fun `adds a trimmed item`() = runTest {
        val result = repository.addItem("  Eggs  ")

        assertEquals(AddPantryItemResult.Added, result)
        assertEquals("Eggs", dao.items.single().name)
        assertEquals("eggs", dao.items.single().normalizedName)
    }

    @Test
    fun `rejects duplicates regardless of case`() = runTest {
        repository.addItem("Eggs")

        val result = repository.addItem("eggs")

        assertEquals(AddPantryItemResult.AlreadyExists, result)
        assertEquals(1, dao.items.size)
    }

    @Test
    fun `rejects blank names`() = runTest {
        assertEquals(AddPantryItemResult.Blank, repository.addItem("   "))
        assertEquals(0, dao.items.size)
    }

    @Test
    fun `removes by id`() = runTest {
        repository.addItem("Rice")
        val id = dao.items.single().id

        repository.removeItem(id)

        assertNull(dao.items.firstOrNull())
        assertNotNull(dao.deleted.singleOrNull())
    }

    private class FakePantryDao : PantryDao {
        val items = mutableListOf<PantryItemEntity>()
        val deleted = mutableListOf<Long>()
        private var nextId = 1L

        override fun observeAll(): Flow<List<PantryItemEntity>> = flowOf(items.toList())

        override suspend fun findByName(normalizedName: String): PantryItemEntity? =
            items.firstOrNull { it.normalizedName == normalizedName }

        override suspend fun insert(item: PantryItemEntity): Long {
            val stored = item.copy(id = nextId++)
            items += stored
            return stored.id
        }

        override suspend fun deleteById(id: Long) {
            deleted += id
            items.removeAll { it.id == id }
        }

        override suspend fun clear() {
            items.clear()
        }

        override suspend fun count(): Int = items.size
    }
}
