package com.mealfit.ui.common

import com.mealfit.domain.search.UnitSystem
import java.util.Locale

/**
 * The catalogue stores ingredient measures as text. We only convert measures
 * that are unambiguous weights; cups, spoons and "1 onion" stay untouched so we
 * never invent a conversion. Used for display, never for calculations.
 */
fun formatIngredientMeasure(measure: String, units: UnitSystem): String {
    if (units == UnitSystem.Metric) return measure
    val match = GRAMS.find(measure.trim()) ?: return measure
    val value = match.groupValues[1].replace(',', '.').toDoubleOrNull() ?: return measure
    val grams = if (match.groupValues[2].equals("kg", ignoreCase = true)) value * 1000 else value
    return if (grams >= 453.0) {
        String.format(Locale.getDefault(), "%.1f lb", grams / 453.592)
    } else {
        String.format(Locale.getDefault(), "%.1f oz", grams / 28.3495)
    }
}

private val GRAMS = Regex("^(\\d+(?:[.,]\\d+)?)\\s*(kg|g)$", RegexOption.IGNORE_CASE)
