package com.mealfit.domain.matching

import com.mealfit.domain.model.PantryItem
import com.mealfit.domain.model.Recipe
import com.mealfit.domain.model.RecipeIngredient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MealEngineTest {

    private val engine = MealEngine()

    @Test
    fun `splits ingredients into have and missing`() {
        val recipe = recipe(
            "1",
            "Chicken rice",
            "chicken breasts",
            "rice",
            "soy sauce",
        )
        val pantry = listOf(pantry("chicken"), pantry("Rice"))

        val ranked = engine.rankOne(recipe, pantry.map { it.name })

        assertEquals(listOf("chicken breasts", "rice"), ranked.have.map { it.name })
        assertEquals(listOf("soy sauce"), ranked.missing.map { it.name })
        assertEquals(2f / 3f, ranked.coverage, 0.001f)
    }

    @Test
    fun `semantic aliases count as pantry matches`() {
        val recipe = recipe("1", "Peppers", "bell pepper", "rice")

        val ranked = engine.rank(
            recipes = listOf(recipe),
            pantry = listOf(pantry("capsicum")),
            extraNames = setOf("bell pepper"),
        )

        assertEquals(listOf("bell pepper"), ranked.first().have.map { it.name })
    }

    @Test
    fun `semantic alias matches a described ingredient but not another pepper`() {
        val recipe = recipe("1", "Roast", "red bell peppers", "black pepper")

        val ranked = engine.rank(
            recipes = listOf(recipe),
            pantry = listOf(pantry("capsicum")),
            extraNames = setOf("bell pepper"),
        )

        assertEquals(listOf("red bell peppers"), ranked.first().have.map { it.name })
    }

    @Test
    fun `ranks higher coverage first`() {
        val full = recipe("1", "Full", "eggs", "milk")
        val partial = recipe("2", "Partial", "eggs", "flour", "sugar")

        val ranked = engine.rank(listOf(partial, full), listOf(pantry("eggs"), pantry("milk")))

        assertEquals(listOf("Full", "Partial"), ranked.map { it.recipe.name })
        assertEquals(1f, ranked.first().coverage, 0.001f)
    }

    @Test
    fun `only-with-matches filter drops recipes without pantry overlap`() {
        val matched = recipe("1", "Matched", "eggs")
        val unmatched = recipe("2", "Unmatched", "beef", "wine")

        val ranked = engine.rank(
            recipes = listOf(matched, unmatched),
            pantry = listOf(pantry("eggs")),
            onlyWithMatches = true,
        )

        assertEquals(listOf("Matched"), ranked.map { it.recipe.name })
    }

    @Test
    fun `empty pantry keeps every recipe with zero coverage`() {
        val ranked = engine.rank(listOf(recipe("1", "Any", "eggs")), emptyList())

        assertEquals(1, ranked.size)
        assertEquals(0f, ranked.first().coverage, 0.001f)
        assertTrue(ranked.first().missing.isNotEmpty())
    }

    @Test
    fun `budget keeps only recipes whose known cost fits`() {
        val cheap = recipe("1", "Cheap", "eggs")
        val pricey = recipe("2", "Pricey", "beef")
        val costs = mapOf("1" to 1.5, "2" to 4.0)

        val ranked = engine.rank(
            recipes = listOf(cheap, pricey),
            pantry = emptyList(),
            budgetPerServing = 2.0,
            costFor = { costs[it.id] },
        )

        assertEquals(listOf("Cheap"), ranked.map { it.recipe.name })
        assertEquals(1.5, ranked.first().costPerServing!!, 0.001)
    }

    @Test
    fun `recipes with unknown cost are dropped when a budget is active`() {
        val known = recipe("1", "Known", "eggs")
        val unknown = recipe("2", "Unknown", "wine")

        val ranked = engine.rank(
            recipes = listOf(known, unknown),
            pantry = emptyList(),
            budgetPerServing = 10.0,
            costFor = { if (it.id == "1") 2.0 else null },
        )

        assertEquals(listOf("Known"), ranked.map { it.recipe.name })
    }

    @Test
    fun `cheaper recipes come first at equal coverage`() {
        val pricey = recipe("1", "Pricey", "eggs")
        val cheap = recipe("2", "Cheap", "eggs")
        val costs = mapOf("1" to 3.0, "2" to 1.0)

        val ranked = engine.rank(
            recipes = listOf(pricey, cheap),
            pantry = listOf(pantry("eggs")),
            costFor = { costs[it.id] },
        )

        assertEquals(listOf("Cheap", "Pricey"), ranked.map { it.recipe.name })
    }

    private fun recipe(id: String, name: String, vararg ingredients: String) = Recipe(
        id = id,
        name = name,
        category = null,
        area = null,
        instructions = "",
        imageUrl = null,
        tags = emptyList(),
        ingredients = ingredients.map { RecipeIngredient(it, "") },
    )

    private fun pantry(name: String) = PantryItem(id = name.hashCode().toLong(), name = name, quantity = "")
}
