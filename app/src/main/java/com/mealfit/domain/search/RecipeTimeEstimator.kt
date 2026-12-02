package com.mealfit.domain.search

import com.mealfit.domain.model.Recipe

/**
 * TheMealDB has no cooking-time field, so this is an explicit estimate:
 * the largest time mentioned in the instructions plus prep, or a step-count
 * fallback. The UI marks it as approximate and never presents it as exact.
 */
object RecipeTimeEstimator {

    fun minutes(recipe: Recipe): Int {
        val text = recipe.instructions
        val mentions = TIME.findAll(text).mapNotNull { match ->
            val value = match.groupValues[1].replace(',', '.').toDoubleOrNull() ?: return@mapNotNull null
            val unit = match.groupValues[2].lowercase()
            val isHours = unit.startsWith("h") || unit.startsWith("час")
            (if (isHours) value * 60 else value).toInt()
        }.filter { it > 0 }.maxOrNull()

        if (mentions != null) return (mentions + PREP_MINUTES).coerceIn(5, MAX_MINUTES)

        val steps = text.split(Regex("\\.\\s+|\\n|\\r"))
            .count { it.trim().length >= MIN_STEP_LENGTH }
        return (steps * MINUTES_PER_STEP + PREP_MINUTES).coerceIn(10, MAX_MINUTES)
    }

    private val TIME = Regex(
        """(\d+(?:[.,]\d+)?)\s*(minutes?|mins?|hours?|hrs?|минут[а-я]*|час[а-я]*)""",
        RegexOption.IGNORE_CASE,
    )

    private const val PREP_MINUTES = 10
    private const val MINUTES_PER_STEP = 5
    private const val MIN_STEP_LENGTH = 15
    private const val MAX_MINUTES = 240
}
