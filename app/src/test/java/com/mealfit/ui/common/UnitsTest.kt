package com.mealfit.ui.common

import com.mealfit.domain.search.UnitSystem
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import java.util.Locale

class UnitsTest {

    private lateinit var original: Locale

    @Before
    fun setUp() {
        original = Locale.getDefault()
        Locale.setDefault(Locale.US)
    }

    @After
    fun tearDown() {
        Locale.setDefault(original)
    }

    @Test
    fun `metric keeps the catalogue measure`() {
        assertEquals("400g", formatIngredientMeasure("400g", UnitSystem.Metric))
        assertEquals("1 cup", formatIngredientMeasure("1 cup", UnitSystem.Metric))
    }

    @Test
    fun `imperial converts unambiguous grams`() {
        assertEquals("14.1 oz", formatIngredientMeasure("400g", UnitSystem.Imperial))
        assertEquals("2.2 lb", formatIngredientMeasure("1 kg", UnitSystem.Imperial))
    }

    @Test
    fun `imperial leaves ambiguous measures untouched`() {
        assertEquals("1 cup", formatIngredientMeasure("1 cup", UnitSystem.Imperial))
        assertEquals("Handful", formatIngredientMeasure("Handful", UnitSystem.Imperial))
    }
}
