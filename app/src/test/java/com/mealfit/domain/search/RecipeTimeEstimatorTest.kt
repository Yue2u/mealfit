package com.mealfit.domain.search

import com.mealfit.domain.model.Recipe
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RecipeTimeEstimatorTest {

    private fun recipe(instructions: String) = Recipe(
        id = "1",
        name = "Test",
        category = null,
        area = null,
        instructions = instructions,
        imageUrl = null,
        tags = emptyList(),
        ingredients = emptyList(),
    )

    @Test
    fun `uses the longest explicit time plus prep`() {
        assertEquals(
            40,
            RecipeTimeEstimator.minutes(
                recipe("Chop the onion. Fry for 10 minutes, then simmer for 30 minutes."),
            ),
        )
    }

    @Test
    fun `understands hours`() {
        assertEquals(
            130,
            RecipeTimeEstimator.minutes(recipe("Bake for 2 hours.")),
        )
    }

    @Test
    fun `falls back to the number of steps`() {
        val minutes = RecipeTimeEstimator.minutes(
            recipe(
                "Chop the vegetables and prepare the sauce. " +
                    "Mix everything in a large bowl. " +
                    "Serve warm with rice and herbs.",
            ),
        )

        assertTrue(minutes in 20..40)
    }
}
