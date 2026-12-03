package com.mealfit.ui.screens.discover

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import coil3.compose.AsyncImage
import com.mealfit.R
import com.mealfit.data.network.DataError
import com.mealfit.domain.matching.RankedRecipe
import com.mealfit.domain.search.Diet
import com.mealfit.ui.common.formatMoney
import com.mealfit.ui.components.EmptyState
import com.mealfit.ui.components.GradientHero
import com.mealfit.ui.components.MealFitCard
import com.mealfit.ui.components.MealFitClickableCard
import com.mealfit.ui.components.PillBadge
import com.mealfit.ui.components.SectionHeader
import com.mealfit.ui.components.ShimmerBox
import com.mealfit.ui.components.SoftProgressTrack
import com.mealfit.ui.theme.MealFitSpacing
import kotlin.math.roundToInt

@Composable
fun DiscoverScreen(
    onRecipeClick: (String) -> Unit,
    viewModel: DiscoverViewModel = viewModel(factory = DiscoverViewModel.Factory),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val aiState by viewModel.aiState.collectAsStateWithLifecycle()
    DiscoverContent(
        state = state,
        aiState = aiState,
        onQueryChange = viewModel::onQueryChange,
        onBudgetChange = viewModel::onBudgetChange,
        onClearBudget = viewModel::clearBudget,
        onMaxMinutesChange = viewModel::onMaxMinutesChange,
        onMaxKcalChange = viewModel::onMaxKcalChange,
        onMinProteinChange = viewModel::onMinProteinChange,
        onTogglePantry = viewModel::togglePantryOnly,
        onClearFilters = viewModel::clearFilters,
        onAiParse = viewModel::runAiParse,
        onRetry = viewModel::retry,
        onRecipeClick = onRecipeClick,
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DiscoverContent(
    state: DiscoverUiState,
    aiState: AiParseUiState,
    onQueryChange: (String) -> Unit,
    onBudgetChange: (String) -> Unit,
    onClearBudget: () -> Unit,
    onMaxMinutesChange: (String) -> Unit,
    onMaxKcalChange: (String) -> Unit,
    onMinProteinChange: (String) -> Unit,
    onTogglePantry: () -> Unit,
    onClearFilters: () -> Unit,
    onAiParse: () -> Unit,
    onRetry: () -> Unit,
    onRecipeClick: (String) -> Unit,
) {
    val locale = LocalConfiguration.current.locales[0]
    val showSkeleton = state.isRefreshing && state.items.isEmpty()

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            horizontal = MealFitSpacing.screenHorizontal,
            vertical = MealFitSpacing.screenVertical,
        ),
        verticalArrangement = Arrangement.spacedBy(MealFitSpacing.md),
    ) {
        item(key = "hero") {
            DiscoverHero(
                query = state.query,
                onQueryChange = onQueryChange,
                onClearQuery = { onQueryChange("") },
            )
        }

        if (state.pantrySize > 0 || state.filters.hasFilters || aiState.ready) {
            item(key = "chips") {
                FilterChipsRow(
                    state = state,
                    aiState = aiState,
                    onTogglePantry = onTogglePantry,
                    onAiParse = onAiParse,
                    onClearFilters = onClearFilters,
                )
            }
        }

        item(key = "budget") {
            OutlinedTextField(
                value = state.budgetText,
                onValueChange = onBudgetChange,
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                shape = MaterialTheme.shapes.large,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                label = { Text(stringResource(R.string.discover_budget_label, state.currency)) },
                placeholder = { Text(stringResource(R.string.discover_budget_hint)) },
                trailingIcon = {
                    if (state.budgetText.isNotEmpty()) {
                        IconButton(onClick = onClearBudget) {
                            Icon(
                                imageVector = Icons.Filled.Clear,
                                contentDescription = stringResource(R.string.discover_budget_clear),
                            )
                        }
                    }
                },
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                    focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                ),
            )
        }

        item(key = "nutrition_filters") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = state.maxMinutesText,
                        onValueChange = onMaxMinutesChange,
                        modifier = Modifier.weight(1f),
                        singleLine = true,
                        shape = MaterialTheme.shapes.large,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        label = { Text(stringResource(R.string.discover_max_time)) },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                        ),
                    )
                    OutlinedTextField(
                        value = state.maxKcalText,
                        onValueChange = onMaxKcalChange,
                        modifier = Modifier.weight(1f),
                        singleLine = true,
                        shape = MaterialTheme.shapes.large,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        label = { Text(stringResource(R.string.discover_max_kcal)) },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                        ),
                    )
                }
                OutlinedTextField(
                    value = state.minProteinText,
                    onValueChange = onMinProteinChange,
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    shape = MaterialTheme.shapes.large,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    label = { Text(stringResource(R.string.discover_min_protein)) },
                    supportingText = { Text(stringResource(R.string.discover_time_note)) },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                    ),
                )
            }
        }

        if (state.isRefreshing) {
            item(key = "progress") {
                LinearProgressIndicator(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(CircleShape),
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                )
            }
        }

        state.error?.let { error ->
            item(key = "error") {
                ErrorBanner(error = error, onRetry = onRetry)
            }
        }

        if (state.items.isNotEmpty()) {
            item(key = "results_header") {
                SectionHeader(
                    title = stringResource(R.string.discover_results_title),
                    trailing = {
                        PillBadge(
                            text = pluralStringResource(
                                R.plurals.discover_results_count,
                                state.items.size,
                                state.items.size,
                            ),
                            containerColor = MaterialTheme.colorScheme.secondaryContainer,
                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                        )
                    },
                )
            }
        }

        if (showSkeleton) {
            items(count = 4, key = { "skeleton_$it" }) {
                RecipeSkeleton()
            }
        }

        if (state.items.isEmpty() && !showSkeleton) {
            val hasManualFilters = state.maxMinutesText.isNotEmpty() ||
                state.maxKcalText.isNotEmpty() ||
                state.minProteinText.isNotEmpty()
            item(key = "empty") {
                when {
                    state.filters.hasFilters ||
                        hasManualFilters ||
                        state.onlyPantry ||
                        state.query.isNotBlank() -> MealFitCard(
                        modifier = Modifier.fillMaxWidth(),
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                    ) {
                        EmptyState(
                            emoji = "🍽️",
                            title = stringResource(R.string.discover_no_filter_match_title),
                            message = stringResource(R.string.discover_no_filter_match_message),
                            actionLabel = stringResource(R.string.discover_clear_filters),
                            onAction = {
                                onClearFilters()
                                onClearBudget()
                            },
                        )
                    }

                    state.budgetPerServing != null -> MealFitCard(
                        modifier = Modifier.fillMaxWidth(),
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                    ) {
                        EmptyState(
                            emoji = "💸",
                            title = stringResource(R.string.discover_budget_empty_title),
                            message = stringResource(R.string.discover_empty_budget),
                            actionLabel = stringResource(R.string.discover_filter_clear),
                            onAction = onClearBudget,
                        )
                    }

                    else -> MealFitCard(
                        modifier = Modifier.fillMaxWidth(),
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                    ) {
                        EmptyState(
                            emoji = "📡",
                            title = stringResource(R.string.discover_empty_title),
                            message = stringResource(R.string.discover_empty),
                            actionLabel = stringResource(R.string.action_retry),
                            onAction = onRetry,
                        )
                    }
                }
            }
        }

        items(items = state.items, key = { it.recipe.id }) { ranked ->
            RecipeCard(
                ranked = ranked,
                currency = state.currency,
                showMatch = state.pantrySize > 0,
                kcalPerServing = state.kcalByRecipe[ranked.recipe.id],
                onClick = { onRecipeClick(ranked.recipe.id) },
                modifier = Modifier.animateItem(),
            )
        }

        item(key = "bottom_space") {
            Spacer(modifier = Modifier.height(MealFitSpacing.sm))
        }
    }
}

@Composable
private fun DiscoverHero(
    query: String,
    onQueryChange: (String) -> Unit,
    onClearQuery: () -> Unit,
) {
    GradientHero(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = stringResource(R.string.discover_hero_title),
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onPrimaryContainer,
        )
        Text(
            text = stringResource(R.string.discover_hero_subtitle),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.82f),
            modifier = Modifier.padding(top = MealFitSpacing.xs),
        )
        Spacer(Modifier.height(MealFitSpacing.lg))
        OutlinedTextField(
            value = query,
            onValueChange = onQueryChange,
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            shape = CircleShape,
            placeholder = {
                Text(
                    text = stringResource(R.string.discover_search_hint),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            },
            leadingIcon = {
                Icon(
                    imageVector = Icons.Filled.Search,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            },
            trailingIcon = {
                if (query.isNotEmpty()) {
                    IconButton(onClick = onClearQuery) {
                        Icon(
                            imageVector = Icons.Filled.Clear,
                            contentDescription = stringResource(R.string.discover_search_clear),
                        )
                    }
                }
            },
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = MaterialTheme.colorScheme.surface,
                unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                focusedBorderColor = Color.Transparent,
                unfocusedBorderColor = Color.Transparent,
            ),
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FilterChipsRow(
    state: DiscoverUiState,
    aiState: AiParseUiState,
    onTogglePantry: () -> Unit,
    onAiParse: () -> Unit,
    onClearFilters: () -> Unit,
) {
    val maxTime = state.maxMinutesText.toIntOrNull() ?: state.filters.maxMinutes
    val maxKcal = state.maxKcalText.toIntOrNull() ?: state.filters.maxKcalPerServing
    val minProtein = state.minProteinText.replace(',', '.').toDoubleOrNull()
        ?: state.filters.minProteinPerServing
    val hasManualFilters = state.maxMinutesText.isNotEmpty() ||
        state.maxKcalText.isNotEmpty() ||
        state.minProteinText.isNotEmpty()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(MealFitSpacing.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (aiState.ready || aiState.parsing || aiState.used) {
            AssistChip(
                onClick = onAiParse,
                enabled = aiState.ready && !aiState.parsing,
                shape = CircleShape,
                label = {
                    Text(
                        stringResource(
                            if (aiState.parsing) R.string.discover_ai_parsing
                            else R.string.discover_ai_parse,
                        ),
                    )
                },
                colors = AssistChipDefaults.assistChipColors(
                    containerColor = if (aiState.used) {
                        MaterialTheme.colorScheme.tertiaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerHigh
                    },
                    labelColor = if (aiState.used) {
                        MaterialTheme.colorScheme.onTertiaryContainer
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                ),
            )
        }
        if (state.pantrySize > 0) {
            FilterChip(
                selected = state.onlyPantry,
                onClick = onTogglePantry,
                shape = CircleShape,
                label = { Text(stringResource(R.string.discover_match_pantry)) },
                colors = FilterChipDefaults.filterChipColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    labelColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    selectedContainerColor = MaterialTheme.colorScheme.primary,
                    selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                ),
            )
        }
        state.filters.cuisine?.let { cuisine ->
            AssistChip(
                onClick = {},
                shape = CircleShape,
                label = { Text(stringResource(R.string.discover_filter_cuisine, cuisine)) },
                colors = AssistChipDefaults.assistChipColors(
                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                    labelColor = MaterialTheme.colorScheme.onSecondaryContainer,
                ),
            )
        }
        if (state.filters.diet != Diet.Any) {
            AssistChip(
                onClick = {},
                shape = CircleShape,
                label = { Text(stringResource(state.filters.diet.labelRes())) },
                colors = AssistChipDefaults.assistChipColors(
                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                    labelColor = MaterialTheme.colorScheme.onSecondaryContainer,
                ),
            )
        }
        state.filters.maxCostPerServing?.let { maxCost ->
            val locale = LocalConfiguration.current.locales[0]
            AssistChip(
                onClick = {},
                shape = CircleShape,
                label = {
                    Text(
                        stringResource(
                            R.string.discover_filter_cost,
                            formatMoney(maxCost, state.currency, locale),
                        ),
                    )
                },
                colors = AssistChipDefaults.assistChipColors(
                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                    labelColor = MaterialTheme.colorScheme.onSecondaryContainer,
                ),
            )
        }
        maxTime?.let { value ->
            AssistChip(
                onClick = {},
                shape = CircleShape,
                label = { Text(stringResource(R.string.discover_filter_time, value)) },
                colors = AssistChipDefaults.assistChipColors(
                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                    labelColor = MaterialTheme.colorScheme.onSecondaryContainer,
                ),
            )
        }
        maxKcal?.let { value ->
            AssistChip(
                onClick = {},
                shape = CircleShape,
                label = { Text(stringResource(R.string.discover_filter_kcal, value)) },
                colors = AssistChipDefaults.assistChipColors(
                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                    labelColor = MaterialTheme.colorScheme.onSecondaryContainer,
                ),
            )
        }
        minProtein?.let { value ->
            AssistChip(
                onClick = {},
                shape = CircleShape,
                label = {
                    Text(stringResource(R.string.discover_filter_protein, value.roundToInt()))
                },
                colors = AssistChipDefaults.assistChipColors(
                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                    labelColor = MaterialTheme.colorScheme.onSecondaryContainer,
                ),
            )
        }
        if (state.filters.hasFilters || hasManualFilters) {
            TextButton(onClick = onClearFilters) {
                Text(stringResource(R.string.discover_filter_clear))
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RecipeCard(
    ranked: RankedRecipe,
    currency: String,
    showMatch: Boolean,
    kcalPerServing: Int?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val recipe = ranked.recipe
    val locale = LocalConfiguration.current.locales[0]
    val colors = MaterialTheme.colorScheme
    MealFitClickableCard(
        onClick = onClick,
        modifier = modifier
            .fillMaxWidth()
            .animateContentSize(),
        contentPadding = PaddingValues(MealFitSpacing.sm),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(MealFitSpacing.md),
        ) {
            Box(
                modifier = Modifier
                    .size(104.dp)
                    .clip(RoundedCornerShape(18.dp)),
            ) {
                AsyncImage(
                    model = recipe.imageUrl,
                    contentDescription = stringResource(R.string.discover_photo_cd, recipe.name),
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    Color.Transparent,
                                    Color.Black.copy(alpha = 0.35f),
                                ),
                            ),
                        ),
                )
                ranked.costPerServing?.let { cost ->
                    PillBadge(
                        text = formatMoney(cost, currency, locale),
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(MealFitSpacing.sm),
                        containerColor = Color.Black.copy(alpha = 0.55f),
                        contentColor = Color.White,
                    )
                }
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(vertical = MealFitSpacing.xs),
                verticalArrangement = Arrangement.spacedBy(MealFitSpacing.xs),
            ) {
                Text(
                    text = recipe.name,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                val meta = listOfNotNull(recipe.area, recipe.category).joinToString(" · ")
                if (meta.isNotEmpty()) {
                    Text(
                        text = meta,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(MealFitSpacing.xs),
                    verticalArrangement = Arrangement.spacedBy(MealFitSpacing.xs),
                ) {
                    if (kcalPerServing != null) {
                        PillBadge(
                            text = stringResource(R.string.plan_kcal_meal, kcalPerServing),
                            containerColor = colors.tertiaryContainer,
                            contentColor = colors.onTertiaryContainer,
                        )
                    }
                    if (showMatch && ranked.total > 0) {
                        PillBadge(
                            text = stringResource(
                                R.string.discover_uses,
                                ranked.have.size,
                                ranked.total,
                            ),
                            containerColor = colors.primaryContainer,
                            contentColor = colors.onPrimaryContainer,
                        )
                    }
                }

                if (showMatch && ranked.total > 0) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        SoftProgressTrack(
                            fraction = ranked.coverage,
                            modifier = Modifier.weight(1f),
                            height = 6.dp,
                        )
                        Spacer(Modifier.width(MealFitSpacing.sm))
                        Text(
                            text = if (ranked.missing.isEmpty()) {
                                stringResource(R.string.discover_nothing_to_buy)
                            } else {
                                pluralStringResource(
                                    R.plurals.missing_ingredient_count,
                                    ranked.missing.size,
                                    ranked.missing.size,
                                )
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = if (ranked.missing.isEmpty()) colors.primary else colors.onSurfaceVariant,
                        )
                    }
                } else {
                    Text(
                        text = pluralStringResource(
                            R.plurals.recipe_ingredient_count,
                            recipe.ingredients.size,
                            recipe.ingredients.size,
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun RecipeSkeleton() {
    MealFitCard(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(MealFitSpacing.sm),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(MealFitSpacing.md)) {
            ShimmerBox(
                modifier = Modifier
                    .size(104.dp),
                shape = RoundedCornerShape(18.dp),
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(vertical = MealFitSpacing.sm),
                verticalArrangement = Arrangement.spacedBy(MealFitSpacing.sm),
            ) {
                ShimmerBox(
                    modifier = Modifier
                        .fillMaxWidth(0.85f)
                        .height(18.dp),
                    shape = MaterialTheme.shapes.small,
                )
                ShimmerBox(
                    modifier = Modifier
                        .fillMaxWidth(0.55f)
                        .height(12.dp),
                )
                ShimmerBox(
                    modifier = Modifier
                        .fillMaxWidth(0.7f)
                        .height(22.dp),
                )
            }
        }
    }
}

@Composable
private fun ErrorBanner(error: DataError, onRetry: () -> Unit) {
    MealFitCard(
        modifier = Modifier.fillMaxWidth(),
        containerColor = MaterialTheme.colorScheme.errorContainer,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(MealFitSpacing.sm),
        ) {
            Icon(
                imageVector = Icons.Filled.Warning,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onErrorContainer,
            )
            Text(
                text = error.toMessage(),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onErrorContainer,
                modifier = Modifier.weight(1f),
            )
            TextButton(onClick = onRetry) {
                Text(
                    text = stringResource(R.string.action_retry),
                    color = MaterialTheme.colorScheme.onErrorContainer,
                )
            }
        }
    }
}

@Composable
private fun DataError.toMessage(): String = when (this) {
    DataError.Network -> stringResource(R.string.error_network)
    is DataError.Http -> stringResource(R.string.error_http, code)
    DataError.Parse -> stringResource(R.string.error_parse)
    is DataError.Unknown -> stringResource(R.string.error_unknown)
}

private fun Diet.labelRes(): Int = when (this) {
    Diet.Any -> R.string.discover_filter_any
    Diet.Vegetarian -> R.string.discover_filter_vegetarian
    Diet.Vegan -> R.string.discover_filter_vegan
}
