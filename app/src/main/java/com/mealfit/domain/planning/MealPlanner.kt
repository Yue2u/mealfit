package com.mealfit.domain.planning

import com.mealfit.domain.matching.MealEngine
import com.mealfit.domain.model.Recipe
import com.mealfit.domain.nutrition.NutritionCalculator
import com.mealfit.domain.nutrition.NutritionTable
import com.mealfit.domain.pricing.PriceCalculator
import com.mealfit.domain.pricing.PriceTable
import java.time.LocalDate
import kotlin.math.abs

/**
 * Builds a week of meals inside a budget.
 *
 * The first pass picks from the cheapest candidates (rotating inside that tier
 * so "regenerate" gives a different plan). A second pass spends the remaining
 * budget on the best pantry coverage, so the plan never exceeds the limit just
 * to prefer familiar ingredients.
 */
class MealPlanner(
    private val priceCalculator: PriceCalculator = PriceCalculator(),
    private val nutritionCalculator: NutritionCalculator = NutritionCalculator(),
    private val engine: MealEngine = MealEngine(),
) {

    fun candidates(
        recipes: List<Recipe>,
        pantryNames: List<String>,
        prices: PriceTable,
        nutrition: NutritionTable,
    ): List<MealCandidate> = recipes
        .mapNotNull { recipe ->
            val cost = priceCalculator
                .perServing(recipe, prices, nutrition)
                ?.takeIf { it.isRepresentative }
                ?.perServing
                ?: return@mapNotNull null
            MealCandidate(
                recipe = recipe,
                costPerServing = cost,
                kcalPerServing = nutritionCalculator.perServing(recipe, nutrition)?.perServing?.kcal,
                coverage = engine.rankOne(recipe, pantryNames).coverage,
            )
        }
        .distinctBy { it.recipe.id }
        .sortedWith(compareBy<MealCandidate> { it.costPerServing }.thenBy { it.recipe.name.lowercase() })

    fun plan(
        candidates: List<MealCandidate>,
        budget: Double,
        currency: String,
        days: Int = DEFAULT_DAYS,
        startDate: LocalDate = LocalDate.now(),
        variant: Int = 0,
    ): WeeklyPlan {
        if (candidates.isEmpty() || days <= 0) {
            return WeeklyPlan(emptyList(), budget, currency)
        }

        val limit = budget.coerceAtLeast(0.0)
        val breakfastExists = candidates.any { it.isBreakfast() }
        val cheapest = select(candidates, limit, days, variant, breakfastExists)
        val chosen = if (cheapest.sumOf { it.costPerServing } > limit && variant != 0) {
            select(candidates, limit, days, variant = 0, breakfastExists = breakfastExists)
        } else {
            cheapest
        }
        val upgraded = upgrade(chosen, candidates, limit, breakfastExists)

        val slots = MealSlot.entries
        val planDays = (0 until days).map { day ->
            PlanDay(
                date = startDate.plusDays(day.toLong()),
                meals = slots.mapNotNull { slot ->
                    val index = day * slots.size + slot.ordinal
                    val candidate = upgraded.getOrNull(index) ?: return@mapNotNull null
                    PlannedMeal(
                        slot = slot,
                        recipe = candidate.recipe,
                        costPerServing = candidate.costPerServing,
                        kcalPerServing = candidate.kcalPerServing,
                        coverage = candidate.coverage,
                    )
                },
            )
        }
        return WeeklyPlan(days = planDays, budget = limit, currency = currency)
    }

    private fun select(
        candidates: List<MealCandidate>,
        budget: Double,
        days: Int,
        variant: Int,
        breakfastExists: Boolean,
    ): List<MealCandidate> {
        val chosen = mutableListOf<MealCandidate>()
        val used = mutableSetOf<String>()

        repeat(days * MealSlot.entries.size) { index ->
            val slot = MealSlot.entries[index % MealSlot.entries.size]
            val unused = candidates.filter { it.recipe.id !in used }
            val source = unused.ifEmpty { candidates }
            val preferred = if (slot == MealSlot.Breakfast && breakfastExists) {
                source.filter { it.isBreakfast() }.ifEmpty { source }
            } else {
                source
            }
            val tier = preferred.take(CHEAP_TIER)
            val pick = tier[Math.floorMod(variant + index, tier.size)]
            chosen += pick
            used += pick.recipe.id
        }
        return chosen
    }

    /**
     * Greedy upgrade: while the budget can absorb it, replace a meal with the
     * highest-coverage alternative that is still cheaper than the remaining
     * allowance. Coverage only grows, so this terminates.
     */
    private fun upgrade(
        chosen: List<MealCandidate>,
        candidates: List<MealCandidate>,
        budget: Double,
        breakfastExists: Boolean,
    ): List<MealCandidate> {
        val result = chosen.toMutableList()
        val used = result.mapTo(mutableSetOf()) { it.recipe.id }
        var total = result.sumOf { it.costPerServing }

        while (true) {
            var bestIndex = -1
            var best: MealCandidate? = null

            result.forEachIndexed { index, current ->
                val slot = MealSlot.entries[index % MealSlot.entries.size]
                val remaining = budget - (total - current.costPerServing)
                if (remaining < 0) return@forEachIndexed
                val alternatives = candidates.filter { candidate ->
                    candidate.recipe.id != current.recipe.id &&
                        candidate.recipe.id !in used &&
                        candidate.coverage > current.coverage &&
                        candidate.costPerServing - current.costPerServing <= remaining &&
                        (slot != MealSlot.Breakfast || !breakfastExists || candidate.isBreakfast())
                }
                val candidate = alternatives.maxWithOrNull(
                    compareBy<MealCandidate> { it.coverage }.thenBy { -it.costPerServing },
                ) ?: return@forEachIndexed
                val currentBest = best
                if (currentBest == null || candidate.coverage > currentBest.coverage) {
                    best = candidate
                    bestIndex = index
                }
            }

            val replacement = best
            if (replacement == null || bestIndex < 0) break
            val previous = result[bestIndex]
            used.remove(previous.recipe.id)
            used.add(replacement.recipe.id)
            result[bestIndex] = replacement
            total += replacement.costPerServing - previous.costPerServing
        }
        return result
    }

    private fun MealCandidate.isBreakfast(): Boolean =
        recipe.category?.equals(BREAKFAST_CATEGORY, ignoreCase = true) == true

    companion object {
        const val DEFAULT_DAYS = 7
        private const val CHEAP_TIER = 3
        private const val BREAKFAST_CATEGORY = "Breakfast"
    }
}
