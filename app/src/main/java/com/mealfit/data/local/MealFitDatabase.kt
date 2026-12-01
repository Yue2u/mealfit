package com.mealfit.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.mealfit.data.local.dao.PantryDao
import com.mealfit.data.local.dao.RecipeDao
import com.mealfit.data.local.entity.PantryItemEntity
import com.mealfit.data.local.entity.RecipeEntity
import com.mealfit.data.local.entity.RecipeIngredientEntity

@Database(
    entities = [
        RecipeEntity::class,
        RecipeIngredientEntity::class,
        PantryItemEntity::class,
    ],
    version = 2,
    exportSchema = true,
)
abstract class MealFitDatabase : RoomDatabase() {

    abstract fun recipeDao(): RecipeDao

    abstract fun pantryDao(): PantryDao

    companion object {
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `pantry_items` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `name` TEXT NOT NULL,
                        `normalizedName` TEXT NOT NULL,
                        `quantity` TEXT NOT NULL,
                        `addedAt` INTEGER NOT NULL
                    )
                    """.trimIndent(),
                )
                db.execSQL(
                    "CREATE UNIQUE INDEX IF NOT EXISTS `index_pantry_items_normalizedName` " +
                        "ON `pantry_items` (`normalizedName`)",
                )
            }
        }

        fun create(context: Context): MealFitDatabase =
            Room.databaseBuilder(context, MealFitDatabase::class.java, "mealfit.db")
                .addMigrations(MIGRATION_1_2)
                .fallbackToDestructiveMigrationOnDowngrade(dropAllTables = true)
                .build()
    }
}
