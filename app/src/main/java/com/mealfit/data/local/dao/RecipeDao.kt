package com.mealfit.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import com.mealfit.data.local.RecipeWithIngredients
import com.mealfit.data.local.entity.RecipeEntity
import com.mealfit.data.local.entity.RecipeIngredientEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface RecipeDao {

    @Transaction
    @Query("SELECT * FROM recipes ORDER BY name COLLATE NOCASE ASC")
    fun observeAll(): Flow<List<RecipeWithIngredients>>

    @Transaction
    @Query(
        """
        SELECT * FROM recipes
        WHERE name LIKE '%' || :query || '%'
           OR IFNULL(category, '') LIKE '%' || :query || '%'
           OR IFNULL(area, '') LIKE '%' || :query || '%'
        ORDER BY name COLLATE NOCASE ASC
        """,
    )
    fun observeByQuery(query: String): Flow<List<RecipeWithIngredients>>

    @Transaction
    @Query("SELECT * FROM recipes WHERE id = :id")
    fun observeById(id: String): Flow<RecipeWithIngredients?>

    @Transaction
    @Query("SELECT * FROM recipes WHERE id = :id")
    suspend fun findById(id: String): RecipeWithIngredients?

    @Query("SELECT COUNT(*) FROM recipes")
    suspend fun count(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertRecipes(recipes: List<RecipeEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertIngredients(ingredients: List<RecipeIngredientEntity>)

    @Query("DELETE FROM recipe_ingredients WHERE recipeId IN (:recipeIds)")
    suspend fun deleteIngredientsFor(recipeIds: List<String>)

    @Transaction
    suspend fun replaceAll(recipes: List<RecipeEntity>, ingredients: List<RecipeIngredientEntity>) {
        if (recipes.isEmpty()) return
        deleteIngredientsFor(recipes.map(RecipeEntity::id))
        upsertRecipes(recipes)
        insertIngredients(ingredients)
    }
}
