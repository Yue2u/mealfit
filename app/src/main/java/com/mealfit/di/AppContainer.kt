package com.mealfit.di

import android.content.Context
import com.mealfit.BuildConfig
import com.mealfit.data.ai.LocalChefEngine
import com.mealfit.data.ai.ModelManager
import com.mealfit.data.local.MealFitDatabase
import com.mealfit.data.location.LocationRepository
import com.mealfit.data.location.RegionRepository
import com.mealfit.data.nutrition.NutritionRepository
import com.mealfit.data.pricing.PriceRepository
import com.mealfit.data.repository.PantryRepository
import com.mealfit.data.repository.RecipeRepository
import com.mealfit.data.repository.ShoppingRepository
import com.mealfit.data.settings.SettingsRepository
import com.mealfit.data.network.TheMealDbApi
import androidx.work.WorkManager
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import java.util.concurrent.TimeUnit

/**
 * Manual dependency container: one instance per process, created in [com.mealfit.MealFitApp].
 */
class AppContainer(context: Context) {

    private val json = Json {
        ignoreUnknownKeys = true
        explicitNulls = false
    }

    val okHttpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .apply {
            if (BuildConfig.DEBUG) {
                addInterceptor(
                    HttpLoggingInterceptor().apply {
                        level = HttpLoggingInterceptor.Level.BASIC
                    },
                )
            }
        }
        .build()

    private val retrofit: Retrofit = Retrofit.Builder()
        .baseUrl(BuildConfig.MEALDB_BASE_URL)
        .client(okHttpClient)
        .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
        .build()

    private val api: TheMealDbApi = retrofit.create(TheMealDbApi::class.java)

    private val database: MealFitDatabase = MealFitDatabase.create(context)

    val recipeRepository: RecipeRepository = RecipeRepository(
        api = api,
        dao = database.recipeDao(),
    )

    val pantryRepository: PantryRepository = PantryRepository(
        dao = database.pantryDao(),
    )

    val nutritionRepository: NutritionRepository = NutritionRepository(
        context = context.applicationContext,
        json = json,
    )

    val shoppingRepository: ShoppingRepository = ShoppingRepository(
        dao = database.shoppingDao(),
    )

    val priceRepository: PriceRepository = PriceRepository(
        context = context.applicationContext,
        json = json,
        client = okHttpClient,
    )

    val regionRepository: RegionRepository = RegionRepository(
        context = context.applicationContext,
        json = json,
    )

    val settingsRepository: SettingsRepository = SettingsRepository(
        context = context.applicationContext,
        regions = regionRepository,
    )

    val locationRepository: LocationRepository = LocationRepository(
        context = context.applicationContext,
        regions = regionRepository,
    )

    val modelManager: ModelManager = ModelManager(
        context = context.applicationContext,
        workManager = WorkManager.getInstance(context.applicationContext),
    )

    val chefEngine: LocalChefEngine = LocalChefEngine(
        context = context.applicationContext,
    )
}
