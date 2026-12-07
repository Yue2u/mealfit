package com.mealfit.data.repository

import com.mealfit.data.local.RecipeWithIngredients
import com.mealfit.data.local.dao.RecipeDao
import com.mealfit.data.local.entity.RecipeEntity
import com.mealfit.data.local.entity.RecipeIngredientEntity
import com.mealfit.data.local.toDomain
import com.mealfit.data.network.DataError
import com.mealfit.data.network.Outcome
import com.mealfit.data.network.TheMealDbApi
import com.mealfit.data.network.apiCall
import com.mealfit.data.network.toRecipe
import com.mealfit.domain.model.Recipe
import com.mealfit.domain.search.FoodLexicon
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * Offline-first catalogue: the network fills Room, the UI only ever reads Room.
 */
class RecipeRepository(
    private val api: TheMealDbApi,
    private val dao: RecipeDao,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) {

    fun observeRecipes(query: String): Flow<List<Recipe>> {
        val terms = FoodLexicon.queryTerms(query)
        return dao.observeAll().map { recipes ->
            val mapped = recipes.map(RecipeWithIngredients::toDomain)
            if (terms.isEmpty()) mapped else mapped.filter { FoodLexicon.matches(it, terms) }
        }
    }

    fun observeRecipe(id: String): Flow<Recipe?> =
        dao.observeById(id).map { it?.toDomain() }

    suspend fun recipeCount(): Int = withContext(ioDispatcher) { dao.count() }

    private val catalogueMutex = Mutex()
    @Volatile
    private var catalogueReady = false

    /**
     * Loads the full catalogue once per process when the database is still
     * empty. App start and Discover both call this, so a fresh install has
     * recipes for the Plan screen without the user opening Discover first.
     * Returns null when the catalogue was already available.
     */
    suspend fun ensureCatalogue(): Outcome<Int>? = catalogueMutex.withLock {
        if (catalogueReady) return null
        if (recipeCount() >= FULL_CATALOGUE_MIN_RECIPES) {
            catalogueReady = true
            return null
        }
        val result = refresh("")
        if (result is Outcome.Ok) catalogueReady = true
        result
    }

    /**
     * Fetches meals by name and stores them locally. A blank query loads the
     * whole catalogue: the free API caps a blank search at ~25 meals, so we ask
     * for every first letter instead (~790 meals).
     */
    suspend fun refresh(query: String): Outcome<Int> = withContext(ioDispatcher) {
        val trimmed = query.trim()
        val recipes = if (trimmed.isEmpty()) {
            fetchWholeCatalogue()
        } else {
            fetchByName(FoodLexicon.englishSearchTerm(trimmed) ?: trimmed)
        }
        when (recipes) {
            is Outcome.Err -> recipes
            is Outcome.Ok -> {
                val all = recipes.value
                dao.replaceAll(
                    recipes = all.map { it.toEntity() },
                    ingredients = all.flatMap { it.toIngredientEntities() },
                )
                Outcome.Ok(all.size)
            }
        }
    }

    private suspend fun fetchByName(query: String): Outcome<List<Recipe>> =
        when (val response = apiCall { api.searchByName(query) }) {
            is Outcome.Err -> response
            is Outcome.Ok -> Outcome.Ok(
                response.value.meals.orEmpty().mapNotNull { it.toRecipe() },
            )
        }

    private suspend fun fetchWholeCatalogue(): Outcome<List<Recipe>> {
        val byId = linkedMapOf<String, Recipe>()
        var lastError: DataError? = null
        var successful = 0
        for (letter in CATALOGUE_LETTERS) {
            when (val response = apiCall { api.searchByLetter(letter) }) {
                is Outcome.Ok -> {
                    successful += 1
                    response.value.meals.orEmpty().forEach { meal ->
                        meal.toRecipe()?.let { byId[it.id] = it }
                    }
                }
                is Outcome.Err -> lastError = response.error
            }
        }
        return if (successful == 0) {
            Outcome.Err(lastError ?: DataError.Network)
        } else {
            Outcome.Ok(byId.values.toList())
        }
    }

    private fun Recipe.toEntity(): RecipeEntity = RecipeEntity(
        id = id,
        name = name,
        category = category,
        area = area,
        instructions = instructions,
        imageUrl = imageUrl,
        tags = tags.joinToString(","),
        updatedAt = System.currentTimeMillis(),
    )

    private fun Recipe.toIngredientEntities(): List<RecipeIngredientEntity> =
        ingredients.mapIndexed { position, ingredient ->
            RecipeIngredientEntity(
                recipeId = id,
                position = position,
                name = ingredient.name,
                measure = ingredient.measure,
            )
        }

    companion object {
        /** Below this, the database only has the old 25-meal catalogue. */
        const val FULL_CATALOGUE_MIN_RECIPES = 500

        private val CATALOGUE_LETTERS = ('a'..'z').map(Char::toString)
    }
}
