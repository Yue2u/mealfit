package com.mealfit.ui.screens.plan

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.mealfit.R
import com.mealfit.domain.planning.MealSlot
import com.mealfit.domain.planning.PlanDay
import com.mealfit.domain.planning.PlannedMeal
import com.mealfit.domain.planning.WeeklyPlan
import com.mealfit.ui.common.formatMoney
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun PlanScreen(
    onRecipeClick: (String) -> Unit,
    viewModel: PlanViewModel = viewModel(factory = PlanViewModel.Factory),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    PlanContent(
        state = state,
        onBudgetChange = viewModel::onBudgetChange,
        onRegenerate = viewModel::regenerate,
        onRecipeClick = onRecipeClick,
    )
}

@Composable
private fun PlanContent(
    state: PlanUiState,
    onBudgetChange: (String) -> Unit,
    onRegenerate: () -> Unit,
    onRecipeClick: (String) -> Unit,
) {
    val locale = LocalConfiguration.current.locales[0]
    val plan = state.plan

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(key = "subtitle") {
            Text(
                text = stringResource(R.string.plan_subtitle),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        item(key = "budget") {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    OutlinedTextField(
                        value = state.budgetText,
                        onValueChange = onBudgetChange,
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        label = {
                            Text(stringResource(R.string.plan_budget_label, state.currency))
                        },
                    )
                    Button(
                        onClick = onRegenerate,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(stringResource(R.string.plan_regenerate))
                    }
                }
            }
        }

        when {
            !state.isReady -> item(key = "loading") {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator()
                }
            }

            plan == null || plan.days.isEmpty() -> item(key = "empty") {
                Text(
                    text = stringResource(R.string.plan_empty),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 12.dp),
                )
            }

            else -> {
                item(key = "summary") {
                    SummaryCard(plan = plan, locale = locale)
                }
                items(items = plan.days, key = { it.date.toEpochDay() }) { day ->
                    DayCard(
                        day = day,
                        currency = plan.currency,
                        locale = locale,
                        onRecipeClick = onRecipeClick,
                    )
                }
            }
        }
    }
}

@Composable
private fun SummaryCard(plan: WeeklyPlan, locale: Locale) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = stringResource(R.string.plan_summary_title),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = if (plan.isWithinBudget) {
                    stringResource(
                        R.string.plan_budget_summary,
                        formatMoney(plan.totalCost, plan.currency, locale),
                        formatMoney(plan.budget, plan.currency, locale),
                    )
                } else {
                    stringResource(
                        R.string.plan_over_budget,
                        formatMoney(plan.totalCost, plan.currency, locale),
                        formatMoney(plan.budget, plan.currency, locale),
                    )
                },
                style = MaterialTheme.typography.titleLarge,
                color = if (plan.isWithinBudget) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.error
                },
            )
            val kcal = plan.averageKcalPerDay
            Text(
                text = if (kcal != null) {
                    stringResource(R.string.plan_kcal_per_day, kcal.roundToInt())
                } else {
                    stringResource(R.string.plan_kcal_unknown)
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = pluralStringResource(
                    R.plurals.plan_meal_count,
                    plan.mealCount,
                    plan.mealCount,
                ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun DayCard(
    day: PlanDay,
    currency: String,
    locale: Locale,
    onRecipeClick: (String) -> Unit,
) {
    val formatter = DateTimeFormatter.ofPattern("EEEE, d MMM", locale)
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = day.date.format(formatter).replaceFirstChar { it.titlecase(locale) },
                style = MaterialTheme.typography.titleMedium,
            )
            day.meals.forEachIndexed { index, meal ->
                if (index > 0) {
                    Spacer(modifier = Modifier.height(8.dp))
                }
                MealRow(
                    meal = meal,
                    currency = currency,
                    locale = locale,
                    onClick = { onRecipeClick(meal.recipe.id) },
                )
            }
        }
    }
}

@Composable
private fun MealRow(
    meal: PlannedMeal,
    currency: String,
    locale: Locale,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = stringResource(meal.slot.labelRes()),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
            )
            Text(
                text = meal.recipe.name,
                style = MaterialTheme.typography.bodyLarge,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Column(horizontalAlignment = Alignment.End) {
            Text(
                text = formatMoney(meal.costPerServing, currency, locale),
                style = MaterialTheme.typography.bodyMedium,
            )
            meal.kcalPerServing?.let { kcal ->
                Text(
                    text = stringResource(R.string.plan_kcal_meal, kcal.roundToInt()),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

private fun MealSlot.labelRes(): Int = when (this) {
    MealSlot.Breakfast -> R.string.plan_breakfast
    MealSlot.Lunch -> R.string.plan_lunch
    MealSlot.Dinner -> R.string.plan_dinner
}
