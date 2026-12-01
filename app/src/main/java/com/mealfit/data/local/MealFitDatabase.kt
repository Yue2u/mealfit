package com.mealfit.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import com.mealfit.data.local.dao.RecipeDao
import com.mealfit.data.local.entity.RecipeEntity
import com.mealfit.data.local.entity.RecipeIngredientEntity

@Database(
    entities = [RecipeEntity::class, RecipeIngredientEntity::class],
    version = 1,
    exportSchema = true,
)
abstract class MealFitDatabase : RoomDatabase() {

    abstract fun recipeDao(): RecipeDao

    companion object {
        fun create(context: Context): MealFitDatabase =
            Room.databaseBuilder(context, MealFitDatabase::class.java, "mealfit.db")
                .fallbackToDestructiveMigrationOnDowngrade(dropAllTables = true)
                .build()
    }
}
