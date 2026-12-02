package com.mealfit.data.settings

import android.content.Context
import android.content.res.Resources
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.mealfit.data.location.RegionRepository
import com.mealfit.domain.location.UserSettings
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
            UserSettings(
                region = region,
                city = city,
                weeklyBudget = savedBudget ?: region.defaultWeeklyBudget,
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
    }
}
