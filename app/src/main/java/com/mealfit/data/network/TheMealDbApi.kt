package com.mealfit.data.network

import com.mealfit.BuildConfig
import retrofit2.http.GET
import retrofit2.http.Query

/**
 * TheMealDB v1. The public test key "1" is fine for development and the course demo;
 * a personal free key is expected in `local.properties` for anything beyond that.
 */
interface TheMealDbApi {

    @GET("search.php")
    suspend fun searchByName(
        @Query("s") name: String,
        @Query("k") key: String = BuildConfig.MEALDB_API_KEY,
    ): MealsResponse

    /** The free API returns the whole catalogue by first letter, ~790 meals total. */
    @GET("search.php")
    suspend fun searchByLetter(
        @Query("f") letter: String,
        @Query("k") key: String = BuildConfig.MEALDB_API_KEY,
    ): MealsResponse

    @GET("lookup.php")
    suspend fun lookupById(
        @Query("i") id: String,
        @Query("k") key: String = BuildConfig.MEALDB_API_KEY,
    ): MealsResponse

    @GET("filter.php")
    suspend fun filterByIngredient(
        @Query("i") ingredient: String,
        @Query("k") key: String = BuildConfig.MEALDB_API_KEY,
    ): MealsResponse
}
