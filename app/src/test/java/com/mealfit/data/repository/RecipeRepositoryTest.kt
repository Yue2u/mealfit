package com.mealfit.data.repository

import com.mealfit.data.local.RecipeWithIngredients
import com.mealfit.data.local.dao.RecipeDao
import com.mealfit.data.local.entity.RecipeEntity
import com.mealfit.data.local.entity.RecipeIngredientEntity
import com.mealfit.data.network.DataError
import com.mealfit.data.network.Outcome
import com.mealfit.data.network.TheMealDbApi
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory

@OptIn(ExperimentalCoroutinesApi::class)
class RecipeRepositoryTest {

    private lateinit var server: MockWebServer
    private lateinit var dao: FakeRecipeDao
    private lateinit var repository: RecipeRepository

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
        dao = FakeRecipeDao()
        val api = Retrofit.Builder()
            .baseUrl(server.url("/"))
            .addConverterFactory(
                Json { ignoreUnknownKeys = true }
                    .asConverterFactory("application/json".toMediaType()),
            )
            .build()
            .create(TheMealDbApi::class.java)
        repository = RecipeRepository(api, dao, UnconfinedTestDispatcher())
    }

    @After
    fun tearDown() {
        runCatching { server.shutdown() }
    }

    @Test
    fun `refresh stores meals and ingredients in the local dao`() = runTest {
        server.enqueue(
            MockResponse()
                .setHeader("Content-Type", "application/json")
                .setBody(RESPONSE_JSON),
        )

        val result = repository.refresh("chicken")

        assertTrue(result is Outcome.Ok)
        assertEquals(1, dao.count())
        assertEquals(2, dao.ingredients.size)
        assertEquals("Teriyaki Chicken Casserole", dao.recipes.getValue("52772").name)
    }

    @Test
    fun `russian query finds meals by name and ingredients`() = runTest {
        server.enqueue(
            MockResponse()
                .setHeader("Content-Type", "application/json")
                .setBody(RESPONSE_JSON),
        )
        repository.refresh("chicken")

        val byName = repository.observeRecipes("курица").first().map { it.name }
        val byIngredient = repository.observeRecipes("куриная грудка").first().map { it.name }

        assertEquals(listOf("Teriyaki Chicken Casserole"), byName)
        assertEquals(listOf("Teriyaki Chicken Casserole"), byIngredient)
    }

    @Test
    fun `blank refresh asks every first letter and merges the catalogue`() = runTest {
        server.enqueue(
            MockResponse()
                .setHeader("Content-Type", "application/json")
                .setBody(RESPONSE_JSON),
        )
        repeat(25) {
            server.enqueue(
                MockResponse()
                    .setHeader("Content-Type", "application/json")
                    .setBody("""{"meals":[]}"""),
            )
        }

        val result = repository.refresh("")

        assertTrue(result is Outcome.Ok)
        assertEquals(1, dao.count())
        assertEquals(26, server.requestCount)
    }

    @Test
    fun `http failure is reported without touching the dao`() = runTest {
        server.enqueue(MockResponse().setResponseCode(500))

        val result = repository.refresh("chicken")

        assertEquals(Outcome.Err(DataError.Http(500)), result)
        assertEquals(0, dao.count())
    }

    @Test
    fun `connection failure maps to a network error`() = runTest {
        server.shutdown()

        val result = repository.refresh("chicken")

        assertEquals(Outcome.Err(DataError.Network), result)
    }

    private class FakeRecipeDao : RecipeDao {
        val recipes = linkedMapOf<String, RecipeEntity>()
        val ingredients = mutableListOf<RecipeIngredientEntity>()

        override fun observeAll(): Flow<List<RecipeWithIngredients>> = flowOf(snapshot())

        override fun observeById(id: String): Flow<RecipeWithIngredients?> =
            flowOf(snapshot().firstOrNull { it.recipe.id == id })

        override suspend fun findById(id: String): RecipeWithIngredients? =
            snapshot().firstOrNull { it.recipe.id == id }

        override suspend fun count(): Int = recipes.size

        override suspend fun upsertRecipes(recipes: List<RecipeEntity>) {
            recipes.forEach { this.recipes[it.id] = it }
        }

        override suspend fun insertIngredients(ingredients: List<RecipeIngredientEntity>) {
            this.ingredients += ingredients
        }

        override suspend fun deleteIngredientsFor(recipeIds: List<String>) {
            ingredients.removeAll { it.recipeId in recipeIds }
        }

        private fun snapshot(): List<RecipeWithIngredients> = recipes.values.map { recipe ->
            RecipeWithIngredients(
                recipe = recipe,
                ingredients = ingredients.filter { it.recipeId == recipe.id },
            )
        }
    }

    private companion object {
        val RESPONSE_JSON = """
            {
              "meals": [
                {
                  "idMeal": "52772",
                  "strMeal": "Teriyaki Chicken Casserole",
                  "strCategory": "Chicken",
                  "strArea": "Japanese",
                  "strInstructions": "Preheat oven.",
                  "strMealThumb": "https://example.com/meal.jpg",
                  "strTags": "Meat,Casserole",
                  "strIngredient1": "soy sauce",
                  "strMeasure1": "3/4 cup",
                  "strIngredient2": "chicken breasts",
                  "strMeasure2": "2"
                }
              ]
            }
        """.trimIndent()
    }
}
