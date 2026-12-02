package com.mealfit.domain.search

import com.mealfit.domain.model.Recipe
import com.mealfit.domain.model.RecipeIngredient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class IntentRouterTest {

    private val router = IntentRouter()

    @Test
    fun `extracts cuisine and cost and keeps the dish`() {
        val filters = router.route("cheap Italian pasta under \$2")

        assertEquals("Italian", filters.cuisine)
        assertEquals(2.0, filters.maxCostPerServing!!, 0.001)
        assertEquals("pasta", filters.query)
        assertTrue(filters.hasFilters)
    }

    @Test
    fun `recognises a vegetarian request`() {
        val filters = router.route("vegetarian")

        assertEquals(Diet.Vegetarian, filters.diet)
        assertEquals("", filters.query)
    }

    @Test
    fun `recognises Russian cuisine and diet words`() {
        val filters = router.route("веганский японский суп до 500")

        assertEquals(Diet.Vegan, filters.diet)
        assertEquals("Japanese", filters.cuisine)
        assertEquals(500.0, filters.maxCostPerServing!!, 0.001)
        assertEquals("суп", filters.query)
    }

    @Test
    fun `parses time, calories and protein filters`() {
        val filters = router.route("high protein chicken under 30 min under 500 kcal")

        assertEquals(25.0, filters.minProteinPerServing!!, 0.001)
        assertEquals(30, filters.maxMinutes)
        assertEquals(500, filters.maxKcalPerServing)
        assertNull(filters.maxCostPerServing)
        assertEquals("chicken", filters.query)
    }

    @Test
    fun `parses explicit protein grams`() {
        val filters = router.route("chicken 40g protein 600 kcal")

        assertEquals(40.0, filters.minProteinPerServing!!, 0.001)
        assertEquals(600, filters.maxKcalPerServing)
        assertEquals("chicken", filters.query)
    }

    @Test
    fun `does not treat a time limit as a price`() {
        val filters = router.route("pasta under 25 minutes")

        assertEquals(25, filters.maxMinutes)
        assertNull(filters.maxCostPerServing)
        assertEquals("pasta", filters.query)
    }

    @Test
    fun `plain search stays a plain search`() {
        val filters = router.route("chicken")

        assertEquals("chicken", filters.query)
        assertNull(filters.cuisine)
        assertEquals(Diet.Any, filters.diet)
        assertNull(filters.maxCostPerServing)
        assertFalse(filters.hasFilters)
    }

    @Test
    fun `vegetarian rejects meat but allows dairy`() {
        val meat = recipe("chicken", "rice")
        val dairy = recipe("milk", "flour")

        assertFalse(Diet.Vegetarian.allows(meat))
        assertTrue(Diet.Vegetarian.allows(dairy))
        assertTrue(Diet.Vegan.allows(recipe("rice", "tomato")))
        assertFalse(Diet.Vegan.allows(dairy))
    }

    private fun recipe(vararg ingredients: String) = Recipe(
        id = ingredients.joinToString(),
        name = "Test",
        category = null,
        area = null,
        instructions = "",
        imageUrl = null,
        tags = emptyList(),
        ingredients = ingredients.map { RecipeIngredient(it, "100g") },
    )
}
