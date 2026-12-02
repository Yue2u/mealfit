package com.mealfit.domain.nutrition

import com.mealfit.domain.matching.IngredientMatcher

/**
 * Converts TheMealDB measure strings ("400g", "3/4 cup", "2 tbs", "1 onion",
 * "Handful", "to taste") into grams. Returns null when the measure cannot be
 * interpreted instead of guessing.
 */
object MeasureParser {

    private val quantityRegex =
        Regex("""^(\d+\s+\d+/\d+|\d+/\d+|\d+(?:[.,]\d+)?)\s*(.*)$""")

    fun parse(measure: String, ingredient: String, table: NutritionTable): Double? {
        val text = measure.trim().lowercase().replace(',', '.')
        if (text.isEmpty() || text == "-" || text.contains("to taste") || text.contains("as needed")) {
            return null
        }

        if (text.startsWith("juice of")) {
            val count = leadingNumber(text.removePrefix("juice of")) ?: 1.0
            return count * JUICE_OF_CITRUS_GRAMS
        }
        if (text.startsWith("handful")) {
            return HAND_FUL_GRAMS * (leadingNumber(text) ?: 1.0)
        }
        if (text.startsWith("pinch")) return PINCH_GRAMS
        if (text.startsWith("dash")) return DASH_GRAMS

        val match = quantityRegex.find(text) ?: return null
        val quantity = parseQuantity(match.groupValues[1]) ?: return null
        val rest = match.groupValues[2].trim()
        val density = table.density(ingredient) ?: 1.0

        val gramsPerUnit = when {
            rest.startsWith("kg") -> 1000.0
            rest.startsWith("mg") -> 0.001
            rest.startsWith("g") -> 1.0
            rest.startsWith("oz") -> 28.35
            rest.startsWith("lb") -> 453.6
            rest.startsWith("ml") -> density
            rest == "l" || rest.startsWith("l ") || rest.startsWith("lit") -> 1000.0 * density
            rest.startsWith("tsp") || rest.startsWith("teaspoon") -> 5.0 * density
            rest.startsWith("tbsp") || rest.startsWith("tbs") || rest.startsWith("tablespoon") -> 15.0 * density
            rest.startsWith("cup") -> 240.0 * density
            else -> return table.pieceWeight(ingredient)
                ?.let { pieceWeight -> sanityCheck(quantity * pieceWeight, ingredient) }
        }

        return sanityCheck(quantity * gramsPerUnit, ingredient)
    }

    /**
     * TheMealDB is user-generated and occasionally has typos such as "1 1/2 L"
     * of olive oil for a family dish. Skip implausible amounts instead of
     * turning them into nonsense calories or prices.
     */
    private fun sanityCheck(grams: Double, ingredient: String): Double? = when {
        grams <= 0.0 -> null
        grams > MAX_INGREDIENT_GRAMS -> null
        isFat(ingredient) && grams > MAX_FAT_GRAMS -> null
        else -> grams
    }

    private fun isFat(ingredient: String): Boolean {
        val tokens = IngredientMatcher.normalize(ingredient).split(' ')
        return tokens.any { it in FAT_TOKENS }
    }

    private fun parseQuantity(raw: String): Double? {
        val value = raw.trim()
        if (value.isEmpty()) return null
        return when {
            value.contains('/') && value.contains(' ') -> {
                val (whole, fraction) = value.split(' ', limit = 2)
                val wholePart = whole.toDoubleOrNull() ?: return null
                val fractionPart = parseFraction(fraction) ?: return null
                wholePart + fractionPart
            }

            value.contains('/') -> parseFraction(value)
            else -> value.toDoubleOrNull()
        }
    }

    private fun parseFraction(raw: String): Double? {
        val parts = raw.split('/')
        if (parts.size != 2) return null
        val numerator = parts[0].toDoubleOrNull() ?: return null
        val denominator = parts[1].toDoubleOrNull() ?: return null
        if (denominator == 0.0) return null
        return numerator / denominator
    }

    private fun leadingNumber(text: String): Double? = quantityRegex
        .find(text)
        ?.groupValues
        ?.get(1)
        ?.let(::parseQuantity)

    private const val HAND_FUL_GRAMS = 30.0
    private const val PINCH_GRAMS = 1.0
    private const val DASH_GRAMS = 0.6
    private const val JUICE_OF_CITRUS_GRAMS = 40.0
    private const val MAX_INGREDIENT_GRAMS = 5000.0
    private const val MAX_FAT_GRAMS = 800.0
    private val FAT_TOKENS = setOf("oil", "butter", "ghee", "lard", "margarine", "shortening")
}
