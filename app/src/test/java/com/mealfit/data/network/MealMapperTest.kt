package com.mealfit.data.network

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MealMapperTest {

    private val json = Json { ignoreUnknownKeys = true }

    @Test
    fun `maps ingredients, measures and tags from the flat schema`() {
        val meal = json.decodeFromString<JsonObject>(MEAL_JSON)
        val recipe = requireNotNull(meal.toRecipe())

        assertEquals("52772", recipe.id)
        assertEquals("Teriyaki Chicken Casserole", recipe.name)
        assertEquals("Chicken", recipe.category)
        assertEquals("Japanese", recipe.area)
        assertEquals("https://example.com/meal.jpg", recipe.imageUrl)
        assertEquals(listOf("Meat", "Casserole"), recipe.tags)
        assertEquals(3, recipe.ingredients.size)
        assertEquals("soy sauce", recipe.ingredients[0].name)
        assertEquals("3/4 cup", recipe.ingredients[0].measure)
        assertEquals("chicken breasts", recipe.ingredients[2].name)
    }

    @Test
    fun `skips blank and null ingredient slots`() {
        val json2 = """
            {
              "idMeal": "1",
              "strMeal": "Test",
              "strIngredient1": " egg ",
              "strMeasure1": "2",
              "strIngredient2": "",
              "strMeasure2": "1 cup",
              "strIngredient3": "null",
              "strMeasure3": "",
              "strIngredient4": "milk",
              "strMeasure4": ""
            }
        """.trimIndent()

        val recipe = requireNotNull(json.decodeFromString<JsonObject>(json2).toRecipe())

        assertEquals(listOf("egg", "milk"), recipe.ingredients.map { it.name })
        assertEquals(listOf("2", ""), recipe.ingredients.map { it.measure })
    }

    @Test
    fun `returns null without id or name`() {
        val noId = json.decodeFromString<JsonObject>("""{"strMeal":"No id"}""")
        val noName = json.decodeFromString<JsonObject>("""{"idMeal":"2"}""")

        assertNull(noId.toRecipe())
        assertNull(noName.toRecipe())
    }

    @Test
    fun `tolerates missing optional fields`() {
        val recipe = requireNotNull(
            json.decodeFromString<JsonObject>("""{"idMeal":"3","strMeal":"Plain"}""").toRecipe(),
        )

        assertNull(recipe.category)
        assertNull(recipe.area)
        assertNull(recipe.imageUrl)
        assertTrue(recipe.ingredients.isEmpty())
        assertEquals("", recipe.instructions)
    }

    private companion object {
        val MEAL_JSON = """
            {
              "idMeal": "52772",
              "strMeal": "Teriyaki Chicken Casserole",
              "strDrinkAlternate": null,
              "strCategory": "Chicken",
              "strArea": "Japanese",
              "strInstructions": "Preheat oven to 350 F.",
              "strMealThumb": "https://example.com/meal.jpg",
              "strTags": "Meat,Casserole",
              "strYoutube": "https://example.com/video",
              "strIngredient1": "soy sauce",
              "strMeasure1": "3/4 cup",
              "strIngredient2": "water",
              "strMeasure2": "1/2 cup",
              "strIngredient3": "chicken breasts",
              "strMeasure3": "2",
              "strIngredient4": "",
              "strMeasure4": "",
              "strIngredient20": "",
              "strMeasure20": ""
            }
        """.trimIndent()
    }
}
