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
    val proteinPerServing: Double? = null,
    val fatPerServing: Double? = null,
    val carbsPerServing: Double? = null,
    val coverage: Float,
)

data class PlannedMeal(
    val slot: MealSlot,
    val recipe: Recipe,
    val costPerServing: Double,
    val kcalPerServing: Double?,
    val proteinPerServing: Double? = null,
    val fatPerServing: Double? = null,
    val carbsPerServing: Double? = null,
    val coverage: Float,
    /** 1.5 means one and a half portions; extra dishes are separate entries. */
    val portions: Double = 1.0,
) {
    val totalCostPerPerson: Double get() = costPerServing * portions
    val totalKcal: Double? get() = kcalPerServing?.times(portions)
    val totalProtein: Double? get() = proteinPerServing?.times(portions)
    val totalFat: Double? get() = fatPerServing?.times(portions)
    val totalCarbs: Double? get() = carbsPerServing?.times(portions)
}

data class PlanDay(
    val date: LocalDate,
    val meals: List<PlannedMeal>,
    val eaters: Int = 1,
) {
    val cost: Double get() = meals.sumOf { it.totalCostPerPerson } * eaters

    /**
     * Calories stay per serving/person, not per household: daily targets are
     * personal, while [cost] is what the household actually pays.
     */
    val kcal: Double?
        get() = meals.mapNotNull { it.totalKcal }
            .takeIf { it.size == meals.size && it.isNotEmpty() }
            ?.sum()

    val protein: Double? get() = sumPerServing { it.totalProtein }
    val fat: Double? get() = sumPerServing { it.totalFat }
    val carbs: Double? get() = sumPerServing { it.totalCarbs }

    /** How many eating occasions (slots) the day has, e.g. breakfast/lunch/dinner. */
    val slotCount: Int get() = meals.map { it.slot }.distinct().size

    private fun sumPerServing(selector: (PlannedMeal) -> Double?): Double? =
        meals.mapNotNull(selector)
            .takeIf { it.size == meals.size && it.isNotEmpty() }
            ?.sum()
}

/** Why the plan could not get close to the daily calorie target. */
enum class PlanShortfall {
    Budget,
    Recipes,
    Nutrition,
}

data class WeeklyPlan(
    val days: List<PlanDay>,
    val budget: Double,
    val currency: String,
    val eaters: Int = 1,
    val targetKcalPerDay: Int? = null,
    val shortfall: PlanShortfall? = null,
) {
    val totalCost: Double get() = days.sumOf { it.cost }
    val isWithinBudget: Boolean get() = totalCost <= budget + 0.001

    /** Eating occasions: usually 21 (7 days × 3 slots). */
    val mealCount: Int get() = days.sumOf { it.slotCount }

    /** Actual dishes; larger than [mealCount] when a slot has several dishes. */
    val dishCount: Int get() = days.sumOf { it.meals.size }

    val averageKcalPerDay: Double? get() = average { it.kcal }
    val averageProteinPerDay: Double? get() = average { it.protein }
    val averageFatPerDay: Double? get() = average { it.fat }
    val averageCarbsPerDay: Double? get() = average { it.carbs }

    val isOnCalorieTarget: Boolean
        get() {
            val target = targetKcalPerDay ?: return true
            val average = averageKcalPerDay ?: return false
            return kotlin.math.abs(average - target) <= kcalTolerance(target)
        }

    companion object {
        /** 10% or 100 kcal, whichever is larger. */
        fun kcalTolerance(target: Int): Double = maxOf(100.0, target * 0.10)
    }

    private fun average(selector: (PlanDay) -> Double?): Double? =
        days.mapNotNull(selector)
            .takeIf { it.size == days.size && it.isNotEmpty() }
            ?.average()
}
