package com.mealfit.domain.search

import com.mealfit.domain.model.Recipe
import com.mealfit.domain.model.RecipeIngredient
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DietaryRulesTest {

    private fun recipe(vararg ingredients: String) = Recipe(
        id = "1",
        name = "Test",
        category = "Main",
        area = null,
        instructions = "",
        imageUrl = null,
        tags = emptyList(),
        ingredients = ingredients.map { RecipeIngredient(it, "1") },
    )

    @Test
    fun `vegetarian rejects meat`() {
        assertFalse(DietaryRules(diet = Diet.Vegetarian).allows(recipe("chicken breast", "rice")))
        assertFalse(DietaryRules(diet = Diet.Vegetarian).allows(recipe("roast pork", "rice")))
        assertTrue(DietaryRules(diet = Diet.Vegetarian).allows(recipe("chickpeas", "rice")))
    }

    @Test
    fun `vegan rejects dairy and eggs`() {
        assertFalse(DietaryRules(diet = Diet.Vegan).allows(recipe("milk", "flour")))
        assertFalse(DietaryRules(diet = Diet.Vegan).allows(recipe("egg", "flour")))
        assertTrue(DietaryRules(diet = Diet.Vegan).allows(recipe("tomato", "flour")))
    }

    @Test
    fun `allergies reject matching ingredients`() {
        val rules = DietaryRules(allergies = setOf(Allergen.Dairy, Allergen.Nuts))

        assertFalse(rules.allows(recipe("butter", "flour")))
        assertFalse(rules.allows(recipe("almonds", "honey")))
        assertTrue(rules.allows(recipe("chicken", "rice")))
    }

    @Test
    fun `allergies apply on top of the diet`() {
        val rules = DietaryRules(diet = Diet.Vegetarian, allergies = setOf(Allergen.Eggs))

        assertFalse(rules.allows(recipe("egg", "cheese")))
        assertTrue(rules.allows(recipe("tofu", "rice")))
    }
}
