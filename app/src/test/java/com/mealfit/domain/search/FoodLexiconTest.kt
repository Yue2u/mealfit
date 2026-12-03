package com.mealfit.domain.search

import com.mealfit.domain.matching.MealEngine
import com.mealfit.domain.model.Recipe
import com.mealfit.domain.model.RecipeIngredient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FoodLexiconTest {

    @Test
    fun `russian query finds an english dish name`() {
        val recipe = recipe("Chicken Curry", "chicken breasts", "rice")

        assertTrue(FoodLexicon.matches(recipe, FoodLexicon.queryTerms("курица")))
    }

    @Test
    fun `russian query searches ingredients too`() {
        val recipe = recipe("Sunday Roast", "chicken breasts", "potatoes")

        assertTrue(FoodLexicon.matches(recipe, FoodLexicon.queryTerms("курица")))
        assertTrue(FoodLexicon.matches(recipe, FoodLexicon.queryTerms("куриная грудка")))
    }

    @Test
    fun `every query word has to match`() {
        val soup = recipe("Chicken Soup", "chicken", "water")

        assertTrue(FoodLexicon.matches(soup, FoodLexicon.queryTerms("куриный суп")))
        assertFalse(FoodLexicon.matches(soup, FoodLexicon.queryTerms("куриный торт")))
    }

    @Test
    fun `english queries keep working`() {
        val recipe = recipe("Chicken Curry", "chicken breasts", "rice")

        assertTrue(FoodLexicon.matches(recipe, FoodLexicon.queryTerms("chicken")))
        assertTrue(FoodLexicon.matches(recipe, FoodLexicon.queryTerms("chickens")))
        assertTrue(FoodLexicon.matches(recipe, FoodLexicon.queryTerms("rice")))
        assertFalse(FoodLexicon.matches(recipe, FoodLexicon.queryTerms("beef")))
    }

    @Test
    fun `short stems do not match other words`() {
        val recipe = recipe("Raw Rice", "raw rice", "salt")

        // "сыр" is cheese, not "сырой" (raw).
        assertFalse(FoodLexicon.matches(recipe, FoodLexicon.queryTerms("сыр")))
    }

    @Test
    fun `russian pantry matches an english ingredient`() {
        val recipe = recipe("Roast", "chicken breasts", "rice")

        val ranked = MealEngine().rankOne(recipe, listOf("курица"))

        assertEquals(listOf("chicken breasts"), ranked.have.map { it.name })
    }

    @Test
    fun `english search term translates for the api`() {
        assertEquals("chicken soup", FoodLexicon.englishSearchTerm("куриный суп"))
        assertEquals(null, FoodLexicon.englishSearchTerm("chicken soup"))
    }

    private fun recipe(name: String, vararg ingredients: String) = Recipe(
        id = name,
        name = name,
        category = "Main",
        area = null,
        instructions = "",
        imageUrl = null,
        tags = emptyList(),
        ingredients = ingredients.map { RecipeIngredient(it, "") },
    )
}
