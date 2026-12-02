package com.mealfit.domain.nutrition

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MeasureParserTest {

    private val table = NutritionTable(
        entries = emptyList(),
        pieceWeights = mapOf(
            "onion" to 110.0,
            "chicken breast" to 170.0,
        ),
        densities = mapOf(
            "sugar" to 0.85,
            "olive oil" to 0.92,
            "milk" to 1.03,
            "water" to 1.0,
        ),
    )

    @Test
    fun `parses mass units`() {
        assertEquals(400.0, grams("400g", "chicken"), 0.01)
        assertEquals(1000.0, grams("1 kg", "flour"), 0.01)
        assertEquals(28.35, grams("1 oz", "cheese"), 0.01)
    }

    @Test
    fun `parses volume units with ingredient density`() {
        assertEquals(204.0, grams("1 cup", "sugar"), 0.01)
        assertEquals(27.6, grams("2 tbs", "olive oil"), 0.01)
        assertEquals(185.4, grams("3/4 cup", "milk"), 0.01)
        assertEquals(300.0, grams("300ml", "water"), 0.01)
    }

    @Test
    fun `parses piece counts using piece weights`() {
        assertEquals(220.0, grams("2", "onions"), 0.01)
        assertEquals(170.0, grams("1", "chicken breast"), 0.01)
    }

    @Test
    fun `parses informal measures`() {
        assertEquals(30.0, grams("Handful", "parsley"), 0.01)
        assertEquals(1.0, grams("Pinch", "salt"), 0.01)
        assertEquals(40.0, grams("Juice of 1", "lemon"), 0.01)
    }

    @Test
    fun `returns null when the measure cannot be interpreted`() {
        assertNull(rawGrams("to taste", "salt"))
        assertNull(rawGrams("-", "salt"))
        assertNull(rawGrams("", "salt"))
        assertNull(rawGrams("2", "unknown thing"))
    }

    @Test
    fun `rejects implausible fat amounts from user-generated recipes`() {
        assertNull(rawGrams("1 1/2 L", "olive oil"))
        assertEquals(460.0, grams("500ml", "olive oil"), 0.01)
    }

    private fun grams(measure: String, ingredient: String): Double =
        requireNotNull(rawGrams(measure, ingredient)) { "expected grams for '$measure' / $ingredient" }

    private fun rawGrams(measure: String, ingredient: String): Double? =
        MeasureParser.parse(measure, ingredient, table)
}
