package com.mealfit.domain.search

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class IntentJsonParserTest {

    private val parser = IntentJsonParser()
    private val fallback = MealFilters(query = "")

    @Test
    fun `parses the model JSON and keeps the dish`() {
        val result = parser.parse(
            """```json
            {"query":"curry","cuisine":"Thai","diet":"Vegan","maxCost":10,
             "maxMinutes":30,"maxKcal":500,"minProtein":25}
            ```""",
            fallback,
        )!!

        assertEquals("curry", result.query)
        assertEquals("Thai", result.cuisine)
        assertEquals(Diet.Vegan, result.diet)
        assertEquals(10.0, result.maxCostPerServing!!, 0.001)
        assertEquals(30, result.maxMinutes)
        assertEquals(500, result.maxKcalPerServing)
        assertEquals(25.0, result.minProteinPerServing!!, 0.001)
    }

    @Test
    fun `keeps heuristic values for missing or null fields`() {
        val heuristic = MealFilters(query = "soup", cuisine = "Greek", maxKcalPerServing = 600)
        val result = parser.parse(
            """{"query":null,"cuisine":"Unknown","diet":null,"maxKcal":null}""",
            heuristic,
        )!!

        assertEquals("soup", result.query)
        assertEquals("Greek", result.cuisine)
        assertEquals(600, result.maxKcalPerServing)
    }

    @Test
    fun `model does not override recognised values or mark meat as vegetarian`() {
        val heuristic = MealFilters(
            query = "chicken",
            cuisine = "Thai",
            minProteinPerServing = 25.0,
        )
        val result = parser.parse(
            """{"query":"chicken","cuisine":"Chinese","diet":"Vegetarian","maxMinutes":30}""",
            heuristic,
        )!!

        assertEquals("Thai", result.cuisine)
        assertEquals(Diet.Any, result.diet)
        assertEquals(25.0, result.minProteinPerServing!!, 0.001)
        assertEquals(30, result.maxMinutes)
    }

    @Test
    fun `returns null when the model did not produce JSON`() {
        assertNull(parser.parse("I am not sure", fallback))
    }
}
