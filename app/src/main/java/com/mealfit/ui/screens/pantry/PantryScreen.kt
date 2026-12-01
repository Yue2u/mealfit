package com.mealfit.ui.screens.pantry

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.pluralStringResource
import com.mealfit.R
import com.mealfit.ui.components.PlaceholderScreen

@Composable
fun PantryScreen() {
    PlaceholderScreen(
        titleRes = R.string.pantry_title,
        subtitleRes = R.string.pantry_subtitle,
    ) {
        Text(
            text = pluralStringResource(R.plurals.pantry_item_count, 0, 0),
            style = MaterialTheme.typography.titleLarge,
        )
    }
}
