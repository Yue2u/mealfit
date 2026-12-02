package com.mealfit.domain.planning

import com.mealfit.domain.model.Recipe
import com.mealfit.domain.nutrition.NutritionEntry
import com.mealfit.domain.nutrition.NutritionFacts
import com.mealfit.domain.nutrition.NutritionTable
import com.mealfit.domain.pricing.PriceEntry
import com.mealfit.domain.pricing.PriceTable
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class MealPlannerTest {

    private val planner = MealPlanner()
    private val start = LocalDate.of(2026, 12, 7)

    @Test
    fun `builds seven days with three meals each`() {
        val plan = planner.plan(candidates(30), budget = 100.0, currency = "USD", startDate = start)

        assertEquals(7, plan.days.size)
        assertEquals(21, plan.mealCount)
        assertEquals(listOf(MealSlot.Breakfast, MealSlot.Lunch, MealSlot.Dinner), plan.days.first().meals.map { it.slot })
        assertEquals(start, plan.days.first().date)
    }

    @Test
    fun `keeps the plan inside the budget when possible`() {
        val plan = planner.plan(candidates(30, cost = 1.0), budget = 25.0, currency = "USD", startDate = start)

        assertTrue(plan.totalCost <= 25.0)
        assertTrue(plan.isWithinBudget)
    }

    @Test
    fun `uses breakfast recipes for breakfast slots`() {
        val pool = candidates(20, cost = 1.0, category = "Main") +
            candidates(10, cost = 1.5, category = "Breakfast", idPrefix = "b")

        val plan = planner.plan(pool, budget = 100.0, currency = "USD", startDate = start)

        assertTrue(
            plan.days.all { day ->
                day.meals.first { it.slot == MealSlot.Breakfast }.recipe.category == "Breakfast"
            },
        )
    }

    @Test
    fun `does not repeat recipes when there are enough candidates`() {
        val plan = planner.plan(candidates(40), budget = 100.0, currency = "USD", startDate = start)

        val ids = plan.days.flatMap { day -> day.meals.map { it.recipe.id } }
        assertEquals(ids.size, ids.distinct().size)
    }

    @Test
    fun `reports over budget when the cheapest plan does not fit`() {
        val plan = planner.plan(candidates(30, cost = 2.0), budget = 10.0, currency = "USD", startDate = start)

        assertTrue(plan.totalCost > 10.0)
        assertFalse(plan.isWithinBudget)
        assertEquals(21, plan.mealCount)
    }

    @Test
    fun `spends leftover budget on pantry coverage`() {
        val cheap = candidates(25, cost = 1.0, coverage = 0f)
        val favourite = candidate("favourite", cost = 1.5, coverage = 1f)

        val plan = planner.plan(cheap + favourite, budget = 25.0, currency = "USD", startDate = start)

        assertTrue(plan.isWithinBudget)
        assertEquals(1f, plan.days.flatMap { it.meals }.maxOf { it.coverage }, 0.001f)
        assertTrue(plan.days.flatMap { it.meals }.any { it.recipe.id == "favourite" })
    }

    @Test
    fun `regenerate can change the selection`() {
        val pool = candidates(40)
        val first = planner.plan(pool, budget = 100.0, currency = "USD", startDate = start, variant = 0)
        val second = planner.plan(pool, budget = 100.0, currency = "USD", startDate = start, variant = 1)

        val firstIds = first.days.flatMap { day -> day.meals.map { it.recipe.id } }
        val secondIds = second.days.flatMap { day -> day.meals.map { it.recipe.id } }

        assertTrue(firstIds != secondIds)
    }

    @Test
    fun `candidates skip recipes without a representative price`() {
        val prices = PriceTable(
            entries = listOf(PriceEntry("rice", pricePerKg = 2.0)),
            currency = "USD",
        )
        val nutrition = NutritionTable(
            entries = listOf(NutritionEntry("rice", emptyList(), NutritionFacts(kcal = 365.0))),
        )
        val priced = recipe("priced", "Main").copy(
            ingredients = listOf(com.mealfit.domain.model.RecipeIngredient("rice", "200g")),
        )
        val unpriced = recipe("unpriced", "Main").copy(
            ingredients = listOf(com.mealfit.domain.model.RecipeIngredient("mystery spice", "1 tsp")),
        )

        val candidates = planner.candidates(listOf(priced, unpriced), emptyList(), prices, nutrition)

        assertEquals(listOf("priced"), candidates.map { it.recipe.id })
    }

    private fun candidates(
        count: Int,
        cost: Double = 1.0 + 0.1,
        category: String = "Main",
        coverage: Float = 0f,
        idPrefix: String = "r",
    ): List<MealCandidate> = (0 until count).map { index ->
        candidate(
            id = "$idPrefix$index",
            cost = cost + index * 0.01,
            category = category,
            coverage = coverage,
        )
    }

    private fun candidate(
        id: String,
        cost: Double,
        category: String = "Main",
        coverage: Float = 0f,
    ): MealCandidate = MealCandidate(
        recipe = recipe(id, category),
        costPerServing = cost,
        kcalPerServing = 500.0,
        coverage = coverage,
    )

    private fun recipe(id: String, category: String) = Recipe(
        id = id,
        name = "Recipe $id",
        category = category,
        area = null,
        instructions = "",
        imageUrl = null,
        tags = emptyList(),
        ingredients = emptyList(),
    )
}
