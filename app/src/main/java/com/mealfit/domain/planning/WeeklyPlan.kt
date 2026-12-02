package com.mealfit.domain.planning

import com.mealfit.domain.model.Recipe
import java.time.LocalDate

enum class MealSlot {
    Breakfast,
    Lunch,
    Dinner,
}

data class MealCandidate(
    val recipe: Recipe,
    val costPerServing: Double,
    val kcalPerServing: Double?,
    val coverage: Float,
)

data class PlannedMeal(
    val slot: MealSlot,
    val recipe: Recipe,
    val costPerServing: Double,
    val kcalPerServing: Double?,
    val coverage: Float,
)

data class PlanDay(
    val date: LocalDate,
    val meals: List<PlannedMeal>,
) {
    val cost: Double get() = meals.sumOf { it.costPerServing }

    /** Null when at least one meal has no nutrition estimate. */
    val kcal: Double?
        get() = meals.mapNotNull { it.kcalPerServing }
            .takeIf { it.size == meals.size && it.isNotEmpty() }
            ?.sum()
}

data class WeeklyPlan(
    val days: List<PlanDay>,
    val budget: Double,
    val currency: String,
) {
    val totalCost: Double get() = days.sumOf { it.cost }
    val isWithinBudget: Boolean get() = totalCost <= budget + 0.001
    val mealCount: Int get() = days.sumOf { it.meals.size }

    val averageKcalPerDay: Double?
        get() = days.mapNotNull { it.kcal }
            .takeIf { it.size == days.size && it.isNotEmpty() }
            ?.average()
}
