package com.mealfit.domain.matching

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class IngredientMatcherTest {

    @Test
    fun `normalises case, punctuation and plurals`() {
        assertEquals("chicken breast", IngredientMatcher.normalize("  Chicken Breasts! "))
        assertEquals("tomato", IngredientMatcher.normalize("Tomatoes"))
        assertEquals("berry", IngredientMatcher.normalize("berries"))
    }

    @Test
    fun `matches singular against plural`() {
        assertTrue(IngredientMatcher.matches("Egg", "Eggs"))
        assertTrue(IngredientMatcher.matches("eggs", "egg"))
        assertTrue(IngredientMatcher.matches("Chicken Breast", "chicken breasts"))
    }

    @Test
    fun `matches a generic product against a specific ingredient`() {
        assertTrue(IngredientMatcher.matches("chicken", "chicken breasts"))
        assertTrue(IngredientMatcher.matches("olive oil", "olive oil"))
    }

    @Test
    fun `matches known synonyms`() {
        assertTrue(IngredientMatcher.matches("coriander", "cilantro"))
        assertTrue(IngredientMatcher.matches("aubergine", "eggplant"))
    }

    @Test
    fun `does not match unrelated products`() {
        assertFalse(IngredientMatcher.matches("chicken", "chickpeas"))
        assertFalse(IngredientMatcher.matches("milk", "milk chocolate"))
    }

    @Test
    fun `ignores empty input`() {
        assertFalse(IngredientMatcher.matches("", "eggs"))
        assertFalse(IngredientMatcher.matches("eggs", "   "))
    }
}
