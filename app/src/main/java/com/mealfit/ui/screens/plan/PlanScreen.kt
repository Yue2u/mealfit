package com.mealfit.ui.screens.plan

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.mealfit.R
import com.mealfit.domain.planning.MealSlot
import com.mealfit.domain.planning.PlanDay
import com.mealfit.domain.planning.PlanShortfall
import com.mealfit.domain.planning.PlannedMeal
import com.mealfit.domain.planning.WeeklyPlan
import com.mealfit.ui.common.formatMoney
import com.mealfit.ui.components.EmptyState
import com.mealfit.ui.components.GradientHero
import com.mealfit.ui.components.MealFitCard
import com.mealfit.ui.components.PillBadge
import com.mealfit.ui.components.ShimmerBox
import com.mealfit.ui.components.SoftProgressTrack
import com.mealfit.ui.theme.MealFitSpacing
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
        contentPadding = PaddingValues(
            horizontal = MealFitSpacing.screenHorizontal,
            vertical = MealFitSpacing.screenVertical,
        ),
        verticalArrangement = Arrangement.spacedBy(MealFitSpacing.md),
    ) {
        if (plan != null && plan.days.isNotEmpty()) {
            item(key = "summary") {
                PlanHero(plan = plan, locale = locale, targetKcal = state.targetKcal)
            }
            item(key = "targets") {
                TargetsCard(plan = plan, state = state)
            }
        }

        item(key = "controls") {
            BudgetControls(
                state = state,
                onBudgetChange = onBudgetChange,
                onRegenerate = onRegenerate,
            )
        }

        when {
            !state.isReady -> {
                items(count = 3, key = { "plan_skeleton_$it" }) {
                    PlanSkeleton()
                }
            }

            plan == null || plan.days.isEmpty() -> item(key = "empty") {
                MealFitCard(
                    modifier = Modifier.fillMaxWidth(),
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                ) {
                    EmptyState(
                        emoji = "🍲",
                        title = stringResource(R.string.plan_empty_title),
                        message = stringResource(R.string.plan_empty),
                        actionLabel = stringResource(R.string.plan_regenerate),
                        onAction = onRegenerate,
                    )
                }
            }

            else -> {
                items(items = plan.days, key = { it.date.toEpochDay() }) { day ->
                    DayCard(
                        day = day,
                        currency = plan.currency,
                        locale = locale,
                        onRecipeClick = onRecipeClick,
                        modifier = Modifier.animateItem(),
                    )
                }
            }
        }
    }
}

@Composable
private fun TargetsCard(plan: WeeklyPlan, state: PlanUiState) {
    val colors = MaterialTheme.colorScheme
    MealFitCard(
        modifier = Modifier.fillMaxWidth(),
        containerColor = colors.surfaceContainerLow,
    ) {
        Column(
            modifier = Modifier.padding(MealFitSpacing.lg),
            verticalArrangement = Arrangement.spacedBy(MealFitSpacing.sm),
        ) {
            Text(
                text = stringResource(R.string.plan_targets_title),
                style = MaterialTheme.typography.titleSmall,
            )
            plan.targetKcalPerDay?.let { target ->
                val average = plan.averageKcalPerDay
                if (average != null) {
                    val averageInt = average.roundToInt()
                    val message = when {
                        plan.isOnCalorieTarget -> stringResource(R.string.plan_target_met)
                        plan.shortfall == PlanShortfall.Budget -> stringResource(
                            R.string.plan_target_budget,
                            averageInt,
                            target,
                        )
                        plan.shortfall == PlanShortfall.Nutrition ->
                            stringResource(R.string.plan_target_nutrition)
                        average > target -> stringResource(
                            R.string.plan_target_over,
                            averageInt,
                            target,
                        )
                        else -> stringResource(
                            R.string.plan_target_recipes,
                            averageInt,
                            target,
                        )
                    }
                    Text(
                        text = message,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (plan.isOnCalorieTarget) {
                            colors.primary
                        } else {
                            colors.error
                        },
                    )
                }
            }
            MacroTargetRow(
                label = stringResource(R.string.plan_target_protein),
                current = plan.averageProteinPerDay,
                target = state.targetProtein,
                color = colors.primary,
            )
            MacroTargetRow(
                label = stringResource(R.string.plan_target_fat),
                current = plan.averageFatPerDay,
                target = state.targetFat,
                color = colors.tertiary,
            )
            MacroTargetRow(
                label = stringResource(R.string.plan_target_carbs),
                current = plan.averageCarbsPerDay,
                target = state.targetCarbs,
                color = colors.secondary,
            )
        }
    }
}

@Composable
private fun MacroTargetRow(
    label: String,
    current: Double?,
    target: Double,
    color: Color,
) {
    val fraction = if (target > 0 && current != null) {
        (current / target).toFloat().coerceIn(0f, 1f)
    } else {
        0f
    }
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(modifier = Modifier.fillMaxWidth()) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = stringResource(
                    R.string.plan_target_grams,
                    current?.roundToInt() ?: 0,
                    target.roundToInt(),
                ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        LinearProgressIndicator(
            progress = { fraction },
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp),
            color = color,
            trackColor = color.copy(alpha = 0.16f),
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PlanHero(plan: WeeklyPlan, locale: Locale, targetKcal: Int) {
    val fraction by animateFloatAsState(
        targetValue = if (plan.budget > 0) {
            (plan.totalCost / plan.budget).toFloat().coerceIn(0f, 1f)
        } else {
            0f
        },
        animationSpec = tween(durationMillis = 700),
        label = "budgetFraction",
    )
    val colors = MaterialTheme.colorScheme
    val onHero = colors.onPrimaryContainer

    GradientHero(modifier = Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = stringResource(R.string.plan_summary_title).uppercase(),
                style = MaterialTheme.typography.labelMedium,
                color = onHero.copy(alpha = 0.72f),
                modifier = Modifier.weight(1f),
            )
            PillBadge(
                text = stringResource(
                    if (plan.isWithinBudget) {
                        R.string.plan_under_budget_short
                    } else {
                        R.string.plan_over_budget_short
                    },
                ),
                containerColor = if (plan.isWithinBudget) {
                    colors.surface.copy(alpha = 0.35f)
                } else {
                    colors.error.copy(alpha = 0.22f)
                },
                contentColor = if (plan.isWithinBudget) onHero else colors.error,
            )
        }
        Spacer(Modifier.height(MealFitSpacing.sm))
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
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            color = onHero,
        )
        Spacer(Modifier.height(MealFitSpacing.md))
        Text(
            text = stringResource(R.string.plan_budget_used),
            style = MaterialTheme.typography.labelSmall,
            color = onHero.copy(alpha = 0.7f),
        )
        Spacer(Modifier.height(MealFitSpacing.xs))
        SoftProgressTrack(
            fraction = fraction,
            color = onHero,
            trackColor = onHero.copy(alpha = 0.18f),
            height = 10.dp,
        )
        Spacer(Modifier.height(MealFitSpacing.lg))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(MealFitSpacing.sm),
            verticalArrangement = Arrangement.spacedBy(MealFitSpacing.sm),
        ) {
            val kcal = plan.averageKcalPerDay
            PillBadge(
                text = when {
                    kcal == null -> stringResource(R.string.plan_kcal_unknown)
                    targetKcal > 0 -> stringResource(
                        R.string.plan_kcal_target,
                        kcal.roundToInt(),
                        targetKcal,
                    )
                    else -> stringResource(R.string.plan_kcal_per_day, kcal.roundToInt())
                },
                containerColor = colors.surface.copy(alpha = 0.35f),
                contentColor = onHero,
            )
            PillBadge(
                text = pluralStringResource(
                    R.plurals.plan_meal_count,
                    plan.mealCount,
                    plan.mealCount,
                ),
                containerColor = colors.surface.copy(alpha = 0.35f),
                contentColor = onHero,
            )
            if (plan.eaters > 1) {
                PillBadge(
                    text = stringResource(R.string.plan_people, plan.eaters),
                    containerColor = colors.surface.copy(alpha = 0.35f),
                    contentColor = onHero,
                )
            }
        }
    }
}

@Composable
private fun BudgetControls(
    state: PlanUiState,
    onBudgetChange: (String) -> Unit,
    onRegenerate: () -> Unit,
) {
    MealFitCard(
        modifier = Modifier.fillMaxWidth(),
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        OutlinedTextField(
            value = state.budgetText,
            onValueChange = onBudgetChange,
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            shape = MaterialTheme.shapes.large,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            label = { Text(stringResource(R.string.plan_budget_label, state.currency)) },
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = MaterialTheme.colorScheme.primary,
                unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                focusedContainerColor = MaterialTheme.colorScheme.surface,
                unfocusedContainerColor = MaterialTheme.colorScheme.surface,
            ),
        )
        Spacer(Modifier.height(MealFitSpacing.md))
        Button(
            onClick = onRegenerate,
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp),
            shape = MaterialTheme.shapes.large,
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
            ),
        ) {
            Icon(
                imageVector = Icons.Filled.Refresh,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(MealFitSpacing.sm))
            Text(
                text = stringResource(R.string.plan_regenerate),
                style = MaterialTheme.typography.labelLarge,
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
    modifier: Modifier = Modifier,
) {
    val formatter = DateTimeFormatter.ofPattern("EEEE, d MMM", locale)
    val colors = MaterialTheme.colorScheme
    MealFitCard(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(MealFitSpacing.lg),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = day.date.format(formatter).replaceFirstChar { it.titlecase(locale) },
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.weight(1f),
            )
            day.kcal?.let { kcal ->
                PillBadge(
                    text = stringResource(R.string.plan_kcal_meal, kcal.roundToInt()),
                    containerColor = colors.tertiaryContainer,
                    contentColor = colors.onTertiaryContainer,
                )
            }
            Spacer(Modifier.width(MealFitSpacing.sm))
            PillBadge(
                text = formatMoney(day.cost, currency, locale),
                containerColor = colors.secondaryContainer,
                contentColor = colors.onSecondaryContainer,
            )
        }
        Spacer(Modifier.height(MealFitSpacing.sm))
        day.meals.forEachIndexed { index, meal ->
            if (index > 0) {
                HorizontalDivider(
                    modifier = Modifier.padding(vertical = MealFitSpacing.xs),
                    color = colors.outlineVariant.copy(alpha = 0.4f),
                )
            }
            MealRow(
                meal = meal,
                currency = currency,
                locale = locale,
                eaters = day.eaters,
                onClick = { onRecipeClick(meal.recipe.id) },
            )
        }
    }
}

private fun formatPortions(value: Double, locale: Locale): String =
    if (value % 1.0 == 0.0) value.toInt().toString() else String.format(locale, "%.1f", value)

@Composable
private fun MealRow(
    meal: PlannedMeal,
    currency: String,
    locale: Locale,
    eaters: Int,
    onClick: () -> Unit,
) {
    val accent = meal.slot.accentColor()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(vertical = MealFitSpacing.sm),
        horizontalArrangement = Arrangement.spacedBy(MealFitSpacing.md),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .width(4.dp)
                .height(42.dp)
                .clip(CircleShape),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(CircleShape)
                    .background(accent),
            )
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = stringResource(meal.slot.labelRes()).uppercase(),
                style = MaterialTheme.typography.labelSmall,
                color = accent,
            )
            Text(
                text = if (meal.portions == 1.0) {
                    meal.recipe.name
                } else {
                    stringResource(
                        R.string.plan_dish_with_portions,
                        meal.recipe.name,
                        formatPortions(meal.portions, locale),
                    )
                },
                style = MaterialTheme.typography.bodyLarge,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Column(horizontalAlignment = Alignment.End) {
            Text(
                text = formatMoney(meal.totalCostPerPerson * eaters, currency, locale),
                style = MaterialTheme.typography.labelLarge,
            )
            meal.totalKcal?.let { kcal ->
                Text(
                    text = stringResource(R.string.plan_kcal_meal, kcal.roundToInt()),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun PlanSkeleton() {
    MealFitCard(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(MealFitSpacing.lg),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            ShimmerBox(
                modifier = Modifier
                    .fillMaxWidth(0.45f)
                    .height(18.dp),
            )
            Spacer(Modifier.weight(1f))
            ShimmerBox(
                modifier = Modifier
                    .width(64.dp)
                    .height(24.dp),
                shape = CircleShape,
            )
        }
        Spacer(Modifier.height(MealFitSpacing.md))
        repeat(3) {
            ShimmerBox(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(40.dp),
            )
            Spacer(Modifier.height(MealFitSpacing.sm))
        }
    }
}

@Composable
private fun MealSlot.accentColor(): Color = when (this) {
    MealSlot.Breakfast -> MaterialTheme.colorScheme.secondary
    MealSlot.Lunch -> MaterialTheme.colorScheme.primary
    MealSlot.Dinner -> MaterialTheme.colorScheme.tertiary
}

private fun MealSlot.labelRes(): Int = when (this) {
    MealSlot.Breakfast -> R.string.plan_breakfast
    MealSlot.Lunch -> R.string.plan_lunch
    MealSlot.Dinner -> R.string.plan_dinner
}
