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
            val facts = nutritionCalculator.perServing(recipe, nutrition)?.perServing
            MealCandidate(
                recipe = recipe,
                costPerServing = cost,
                kcalPerServing = facts?.kcal,
                proteinPerServing = facts?.protein,
                fatPerServing = facts?.fat,
                carbsPerServing = facts?.carbs,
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
        eaters: Int = 1,
        targetKcalPerDay: Int? = null,
        targetProteinPerDay: Double? = null,
    ): WeeklyPlan {
        val people = eaters.coerceAtLeast(1)
        if (candidates.isEmpty() || days <= 0) {
            return WeeklyPlan(
                days = emptyList(),
                budget = budget,
                currency = currency,
                eaters = people,
                targetKcalPerDay = targetKcalPerDay,
                shortfall = targetKcalPerDay?.let { PlanShortfall.Recipes },
            )
        }

        // Budget is for the household; selection compares per-serving costs.
        val limit = (budget / people).coerceAtLeast(0.0)
        val breakfastExists = candidates.any { it.isBreakfast() }
        val cheapest = select(candidates, limit, days, variant, breakfastExists)
        val chosen = if (cheapest.sumOf { it.costPerServing } > limit && variant != 0) {
            select(candidates, limit, days, variant = 0, breakfastExists = breakfastExists)
        } else {
            cheapest
        }
        val upgraded = upgrade(chosen, candidates, limit, breakfastExists)
        val balanced = targetKcalPerDay
            ?.let { target -> balance(upgraded, candidates, limit, target, breakfastExists) }
            ?: upgraded
        val proteinTarget = targetProteinPerDay?.takeIf { it > 0 }
        val kcalTarget = targetKcalPerDay
        val proteinBalanced = if (kcalTarget != null && proteinTarget != null) {
            balanceProtein(
                chosen = balanced,
                candidates = candidates,
                limit = limit,
                targetKcal = kcalTarget,
                targetProtein = proteinTarget,
                breakfastExists = breakfastExists,
            )
        } else {
            balanced
        }

        val slots = MealSlot.entries
        val perDay = (0 until days).map { day ->
            slots.mapNotNull { slot ->
                val index = day * slots.size + slot.ordinal
                val candidate = proteinBalanced.getOrNull(index) ?: return@mapNotNull null
                candidate.toPlannedMeal(slot)
            }.toMutableList()
        }.toMutableList()
        val filled = fillCalories(perDay, candidates, limit, targetKcalPerDay, breakfastExists)
        val planDays = filled.mapIndexed { day, meals ->
            PlanDay(
                date = startDate.plusDays(day.toLong()),
                meals = meals,
                eaters = people,
            )
        }
        val shortfall = targetKcalPerDay?.let { target ->
            calorieShortfall(planDays, candidates, limit, target, breakfastExists)
        }
        return WeeklyPlan(
            days = planDays,
            budget = budget.coerceAtLeast(0.0),
            currency = currency,
            eaters = people,
            targetKcalPerDay = targetKcalPerDay,
            shortfall = shortfall,
        )
    }

    /**
     * Greedy calorie pass: on every day, swap a meal for an unused recipe that
     * moves the day closer to the target while staying inside the remaining
     * budget. Higher-calorie swaps run first, then lower-calorie swaps if the
     * day overshoots. Everything else (coverage, variety) is preserved.
     */
    private fun balance(
        chosen: List<MealCandidate>,
        candidates: List<MealCandidate>,
        limit: Double,
        target: Int,
        breakfastExists: Boolean,
    ): List<MealCandidate> {
        val result = chosen.toMutableList()
        val used = result.mapTo(mutableSetOf()) { it.recipe.id }
        var total = result.sumOf { it.costPerServing }
        val tolerance = WeeklyPlan.kcalTolerance(target)
        val slots = MealSlot.entries

        for (day in 0 until result.size / slots.size) {
            val start = day * slots.size
            val end = minOf(start + slots.size, result.size)
            var guard = 0
            while (guard++ < MAX_SWAPS_PER_DAY) {
                val dayKcal = (start until end)
                    .mapNotNull { result[it].kcalPerServing }
                    .takeIf { it.size == end - start }
                    ?.sum()
                    ?: break
                val under = dayKcal < target - tolerance
                val over = dayKcal > target + tolerance
                if (!under && !over) break

                var bestIndex = -1
                var bestCandidate: MealCandidate? = null
                var bestScore = Double.MAX_VALUE

                for (index in start until end) {
                    val current = result[index]
                    val slot = slots[index % slots.size]
                    val currentKcal = current.kcalPerServing ?: continue
                    val remaining = limit - total
                    candidates.forEach { candidate ->
                        val candidateKcal = candidate.kcalPerServing ?: return@forEach
                        if (candidate.recipe.id in used) return@forEach
                        if (slot == MealSlot.Breakfast && breakfastExists && !candidate.isBreakfast()) return@forEach
                        val deltaCost = candidate.costPerServing - current.costPerServing
                        if (under && deltaCost > remaining + EPSILON) return@forEach
                        if (over && deltaCost > 0) return@forEach
                        if (under && candidateKcal <= currentKcal) return@forEach
                        if (over && candidateKcal >= currentKcal) return@forEach
                        val projected = dayKcal - currentKcal + candidateKcal
                        val score = abs(projected - target) + deltaCost * 0.0001
                        if (score < bestScore) {
                            bestScore = score
                            bestIndex = index
                            bestCandidate = candidate
                        }
                    }
                }

                val replacement = bestCandidate
                if (replacement == null || bestIndex < 0) break
                val previous = result[bestIndex]
                result[bestIndex] = replacement
                used.remove(previous.recipe.id)
                used.add(replacement.recipe.id)
                total += replacement.costPerServing - previous.costPerServing
            }
        }
        return result
    }

    /**
     * If calories are still short after the swap pass, add half portions or a
     * second dish to the day until the target is reached or the budget ends.
     * This is what makes "several dishes or 1.5 portions" possible.
     */
    private fun fillCalories(
        days: MutableList<MutableList<PlannedMeal>>,
        candidates: List<MealCandidate>,
        limit: Double,
        target: Int?,
        breakfastExists: Boolean,
    ): List<List<PlannedMeal>> {
        if (target == null) return days.map { it.toList() }
        val tolerance = WeeklyPlan.kcalTolerance(target)
        var totalCost = days.sumOf { day -> day.sumOf { it.totalCostPerPerson } }
        val used = days.flatMapTo(mutableSetOf()) { day -> day.map { it.recipe.id } }

        for (day in days) {
            var guard = 0
            while (guard++ < MAX_ADDITIONS_PER_DAY) {
                val dayKcal = day.mapNotNull { it.totalKcal }
                    .takeIf { it.size == day.size }
                    ?.sum()
                    ?: break
                if (dayKcal >= target - tolerance) break
                val remaining = limit - totalCost
                if (remaining <= EPSILON) break

                var bestScore = abs(dayKcal - target)
                var bestCost = Double.MAX_VALUE
                var bestMealIndex = -1
                var bestAddition: PlannedMeal? = null

                fun consider(
                    projected: Double,
                    proteinGain: Double,
                    cost: Double,
                    mealIndex: Int,
                    addition: PlannedMeal?,
                ) {
                    val score = abs(projected - target) - proteinGain * PROTEIN_GRAMS_WEIGHT
                    if (score < bestScore - EPSILON ||
                        (abs(score - bestScore) <= EPSILON && cost < bestCost)
                    ) {
                        bestScore = score
                        bestCost = cost
                        bestMealIndex = mealIndex
                        bestAddition = addition
                    }
                }

                // Option A: half a portion of a dish already planned for today.
                day.forEachIndexed { index, meal ->
                    val kcal = meal.kcalPerServing ?: return@forEachIndexed
                    if (kcal <= 0) return@forEachIndexed
                    val cost = meal.costPerServing * PORTION_STEP
                    if (cost > remaining + EPSILON) return@forEachIndexed
                    val projected = dayKcal + kcal * PORTION_STEP
                    val proteinGain = (meal.proteinPerServing ?: 0.0) * PORTION_STEP
                    consider(projected, proteinGain, cost, index, null)
                }

                // Option B: a whole extra dish in the day's lightest slot.
                val lightestSlot = MealSlot.entries.minByOrNull { slot ->
                    day.filter { it.slot == slot }.sumOf { it.totalKcal ?: 0.0 }
                } ?: MealSlot.Lunch
                candidates.forEach { candidate ->
                    val kcal = candidate.kcalPerServing ?: return@forEach
                    if (kcal <= 0 || candidate.recipe.id in used) return@forEach
                    if (lightestSlot == MealSlot.Breakfast && breakfastExists && !candidate.isBreakfast()) {
                        return@forEach
                    }
                    val cost = candidate.costPerServing
                    if (cost > remaining + EPSILON) return@forEach
                    val projected = dayKcal + kcal
                    consider(
                        projected = projected,
                        proteinGain = candidate.proteinPerServing ?: 0.0,
                        cost = cost,
                        mealIndex = -1,
                        addition = candidate.toPlannedMeal(lightestSlot),
                    )
                }

                if (bestAddition == null && bestMealIndex < 0) break

                val addition = bestAddition
                if (addition != null) {
                    day += addition
                    used += addition.recipe.id
                } else if (bestMealIndex >= 0) {
                    val meal = day[bestMealIndex]
                    day[bestMealIndex] = meal.copy(portions = meal.portions + PORTION_STEP)
                } else {
                    break
                }
                totalCost += bestCost
            }
        }
        return days.map { it.toList() }
    }

    /**
     * Greedy protein pass: protein targets often need 30-40% of calories, while
     * the cheapest tier is carb-heavy. Swap meals for unused dishes that add
     * protein without pushing the day past the calorie tolerance or the budget.
     * Protein density is preferred over raw protein, so a 900 kcal "protein"
     * dish does not win over a leaner one.
     */
    private fun balanceProtein(
        chosen: List<MealCandidate>,
        candidates: List<MealCandidate>,
        limit: Double,
        targetKcal: Int,
        targetProtein: Double,
        breakfastExists: Boolean,
    ): List<MealCandidate> {
        if (candidates.isEmpty()) return chosen
        val result = chosen.toMutableList()
        val used = result.mapTo(mutableSetOf()) { it.recipe.id }
        var total = result.sumOf { it.costPerServing }
        val slots = MealSlot.entries
        val tolerance = WeeklyPlan.kcalTolerance(targetKcal)
        val proteinTolerance = maxOf(MIN_PROTEIN_TOLERANCE, targetProtein * PROTEIN_TOLERANCE_RATIO)

        for (day in 0 until result.size / slots.size) {
            val start = day * slots.size
            val end = minOf(start + slots.size, result.size)
            var guard = 0
            while (guard++ < MAX_SWAPS_PER_DAY) {
                val dayKcal = (start until end)
                    .mapNotNull { result[it].kcalPerServing }
                    .takeIf { it.size == end - start }
                    ?.sum()
                    ?: break
                val dayProtein = (start until end)
                    .mapNotNull { result[it].proteinPerServing }
                    .takeIf { it.size == end - start }
                    ?.sum()
                    ?: break
                if (dayProtein >= targetProtein - proteinTolerance) break

                var bestIndex = -1
                var best: MealCandidate? = null
                var bestScore = 0.0

                for (index in start until end) {
                    val current = result[index]
                    val slot = slots[index % slots.size]
                    val currentKcal = current.kcalPerServing ?: continue
                    val currentProtein = current.proteinPerServing ?: continue
                    candidates.forEach { candidate ->
                        val candidateKcal = candidate.kcalPerServing ?: return@forEach
                        val candidateProtein = candidate.proteinPerServing ?: return@forEach
                        if (candidate.recipe.id in used) return@forEach
                        if (slot == MealSlot.Breakfast && breakfastExists && !candidate.isBreakfast()) {
                            return@forEach
                        }
                        val gain = candidateProtein - currentProtein
                        if (gain <= EPSILON) return@forEach
                        val deltaCost = candidate.costPerServing - current.costPerServing
                        val projectedCost = total + deltaCost
                        if (projectedCost > limit + EPSILON) return@forEach
                        val projectedKcal = dayKcal - currentKcal + candidateKcal
                        if (projectedKcal > targetKcal + tolerance) return@forEach
                        val kcalPenalty = abs(projectedKcal - targetKcal) / targetKcal
                        val score = gain / targetProtein - kcalPenalty * PROTEIN_KCAL_WEIGHT
                        if (score > bestScore) {
                            bestScore = score
                            bestIndex = index
                            best = candidate
                        }
                    }
                }

                val replacement = best
                if (replacement == null || bestIndex < 0) break
                val previous = result[bestIndex]
                result[bestIndex] = replacement
                used.remove(previous.recipe.id)
                used.add(replacement.recipe.id)
                total += replacement.costPerServing - previous.costPerServing
            }
        }
        return result
    }

    private fun calorieShortfall(
        days: List<PlanDay>,
        candidates: List<MealCandidate>,
        limit: Double,
        target: Int,
        breakfastExists: Boolean,
    ): PlanShortfall? {
        val average = days.mapNotNull { it.kcal }
            .takeIf { it.size == days.size && it.isNotEmpty() }
            ?.average()
            ?: return PlanShortfall.Nutrition
        if (abs(average - target) <= WeeklyPlan.kcalTolerance(target)) return null
        if (average > target) return PlanShortfall.Recipes

        val meals = days.flatMap { it.meals }
        val kcalCandidates = candidates.filter { (it.kcalPerServing ?: 0.0) > 0 }
        if (meals.none { (it.kcalPerServing ?: 0.0) > 0 } && kcalCandidates.isEmpty()) {
            return PlanShortfall.Nutrition
        }
        val cheapestExtra = listOfNotNull(
            meals.filter { (it.kcalPerServing ?: 0.0) > 0 }
                .minOfOrNull { it.costPerServing * PORTION_STEP },
            kcalCandidates.minOfOrNull { it.costPerServing },
        ).minOrNull() ?: return PlanShortfall.Recipes
        val remaining = limit - meals.sumOf { it.totalCostPerPerson }
        return if (remaining < cheapestExtra - EPSILON) {
            PlanShortfall.Budget
        } else {
            PlanShortfall.Recipes
        }
    }

    private fun MealCandidate.toPlannedMeal(slot: MealSlot): PlannedMeal = PlannedMeal(
        slot = slot,
        recipe = recipe,
        costPerServing = costPerServing,
        kcalPerServing = kcalPerServing,
        proteinPerServing = proteinPerServing,
        fatPerServing = fatPerServing,
        carbsPerServing = carbsPerServing,
        coverage = coverage,
    )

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
        private const val MAX_SWAPS_PER_DAY = 24
        private const val MAX_ADDITIONS_PER_DAY = 24
        private const val PORTION_STEP = 0.5
        private const val EPSILON = 1e-6
        private const val MIN_PROTEIN_TOLERANCE = 5.0
        private const val PROTEIN_TOLERANCE_RATIO = 0.05
        private const val PROTEIN_KCAL_WEIGHT = 0.5
        private const val PROTEIN_GRAMS_WEIGHT = 1.0
    }
}
