package com.mealfit.data.settings

import android.content.Context
import android.content.res.Resources
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.mealfit.data.location.RegionRepository
import com.mealfit.domain.location.UserSettings
import com.mealfit.domain.search.Allergen
import com.mealfit.domain.search.Diet
import com.mealfit.domain.search.UnitSystem
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException

private val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(name = "mealfit_settings")

/**
 * Persists the manual region/city choice. With no saved choice the device
 * country decides the currency, so the app starts sensible out of the box.
 */
class SettingsRepository(
    context: Context,
    private val regions: RegionRepository,
) {

    private val dataStore = context.applicationContext.settingsDataStore

    val settings: Flow<UserSettings> = dataStore.data
        .catch { error ->
            if (error is IOException) emit(emptyPreferences()) else throw error
        }
        .map { preferences ->
            val catalog = regions.catalog()
            val savedCode = preferences[REGION_CODE]
            val savedRegion = savedCode?.let(catalog::byCode)
            val region = savedRegion ?: catalog.regionForCountry(systemCountry)
            val savedCity = preferences[CITY]
            val city = savedCity
                ?.takeIf { savedRegion?.code == region.code }
                ?: region.defaultCity
            val savedBudget = preferences[WEEKLY_BUDGET]
                ?.takeIf { preferences[BUDGET_CURRENCY] == region.currency }
            val diet = preferences[DIET]
                ?.let { saved -> Diet.entries.firstOrNull { it.name == saved } }
                ?: Diet.Any
            val allergies = preferences[ALLERGIES].orEmpty()
                .mapNotNull { saved -> Allergen.entries.firstOrNull { it.name == saved } }
                .toSet()
            val units = preferences[UNITS]
                ?.let { saved -> UnitSystem.entries.firstOrNull { it.name == saved } }
                ?: UnitSystem.Metric
            UserSettings(
                region = region,
                city = city,
                weeklyBudget = savedBudget ?: region.defaultWeeklyBudget,
                eaters = (preferences[EATERS] ?: 1).coerceIn(1, 8),
                diet = diet,
                allergies = allergies,
                units = units,
                targetKcal = (preferences[TARGET_KCAL] ?: 2000).coerceIn(800, 6000),
                targetProtein = (preferences[TARGET_PROTEIN] ?: 100.0).coerceIn(10.0, 500.0),
                targetFat = (preferences[TARGET_FAT] ?: 70.0).coerceIn(10.0, 300.0),
                targetCarbs = (preferences[TARGET_CARBS] ?: 250.0).coerceIn(10.0, 800.0),
            )
        }

    suspend fun setRegion(code: String, city: String? = null) {
        dataStore.edit { preferences ->
            preferences[REGION_CODE] = code
            if (city != null) {
                preferences[CITY] = city
            } else {
                preferences.remove(CITY)
            }
        }
    }

    suspend fun setCity(city: String) {
        dataStore.edit { preferences -> preferences[CITY] = city }
    }

    suspend fun setBudget(amount: Double, currency: String) {
        dataStore.edit { preferences ->
            preferences[WEEKLY_BUDGET] = amount
            preferences[BUDGET_CURRENCY] = currency
        }
    }

    suspend fun setEaters(count: Int) {
        dataStore.edit { preferences -> preferences[EATERS] = count.coerceIn(1, 8) }
    }

    suspend fun setDiet(diet: Diet) {
        dataStore.edit { preferences -> preferences[DIET] = diet.name }
    }

    suspend fun setAllergies(allergies: Set<Allergen>) {
        dataStore.edit { preferences ->
            preferences[ALLERGIES] = allergies.mapTo(mutableSetOf()) { it.name }
        }
    }

    suspend fun setUnits(units: UnitSystem) {
        dataStore.edit { preferences -> preferences[UNITS] = units.name }
    }

    suspend fun setDailyTargets(kcal: Int, protein: Double, fat: Double, carbs: Double) {
        dataStore.edit { preferences ->
            preferences[TARGET_KCAL] = kcal.coerceIn(800, 6000)
            preferences[TARGET_PROTEIN] = protein.coerceIn(10.0, 500.0)
            preferences[TARGET_FAT] = fat.coerceIn(10.0, 300.0)
            preferences[TARGET_CARBS] = carbs.coerceIn(10.0, 800.0)
        }
    }

    private companion object {
        /**
         * The system country, not the per-app UI language: a Russian UI on a
         * US phone still starts with US prices.
         */
        val systemCountry: String
            get() = Resources.getSystem().configuration.locales[0].country

        val REGION_CODE = stringPreferencesKey("region_code")
        val CITY = stringPreferencesKey("city")
        val WEEKLY_BUDGET = doublePreferencesKey("weekly_budget")
        val BUDGET_CURRENCY = stringPreferencesKey("budget_currency")
        val EATERS = intPreferencesKey("eaters")
        val DIET = stringPreferencesKey("diet")
        val ALLERGIES = stringSetPreferencesKey("allergies")
        val UNITS = stringPreferencesKey("units")
        val TARGET_KCAL = intPreferencesKey("target_kcal")
        val TARGET_PROTEIN = doublePreferencesKey("target_protein")
        val TARGET_FAT = doublePreferencesKey("target_fat")
        val TARGET_CARBS = doublePreferencesKey("target_carbs")
    }
}
