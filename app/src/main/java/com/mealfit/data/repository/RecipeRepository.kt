package com.mealfit.data.repository

import com.mealfit.data.local.RecipeWithIngredients
import com.mealfit.data.local.dao.RecipeDao
import com.mealfit.data.local.entity.RecipeEntity
import com.mealfit.data.local.entity.RecipeIngredientEntity
import com.mealfit.data.local.toDomain
import com.mealfit.data.network.Outcome
import com.mealfit.data.network.TheMealDbApi
import com.mealfit.data.network.apiCall
import com.mealfit.data.network.toRecipe
import com.mealfit.domain.model.Recipe
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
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
        val trimmed = query.trim()
        val source = if (trimmed.isEmpty()) dao.observeAll() else dao.observeByQuery(trimmed)
        return source.map { recipes -> recipes.map(RecipeWithIngredients::toDomain) }
    }

    fun observeRecipe(id: String): Flow<Recipe?> =
        dao.observeById(id).map { it?.toDomain() }

    suspend fun recipeCount(): Int = withContext(ioDispatcher) { dao.count() }

    /**
     * Fetches meals by name (blank query = whole catalogue) and stores them locally.
     * Returns the number of meals written.
     */
    suspend fun refresh(query: String): Outcome<Int> = withContext(ioDispatcher) {
        when (val response = apiCall { api.searchByName(query.trim()) }) {
            is Outcome.Err -> response
            is Outcome.Ok -> {
                val recipes = response.value.meals.orEmpty().mapNotNull { it.toRecipe() }
                dao.replaceAll(
                    recipes = recipes.map { it.toEntity() },
                    ingredients = recipes.flatMap { it.toIngredientEntities() },
                )
                Outcome.Ok(recipes.size)
            }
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
}
